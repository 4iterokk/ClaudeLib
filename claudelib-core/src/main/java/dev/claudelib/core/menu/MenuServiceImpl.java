package dev.claudelib.core.menu;

import dev.claudelib.api.action.ClickAction;
import dev.claudelib.api.action.ScriptAction;
import dev.claudelib.api.event.MenuCloseEvent;
import dev.claudelib.api.event.MenuOpenEvent;
import dev.claudelib.api.event.MenuReloadEvent;
import dev.claudelib.api.menu.ClickHandler;
import dev.claudelib.api.menu.CloseReason;
import dev.claudelib.api.menu.ConfigError;
import dev.claudelib.api.menu.LoadResult;
import dev.claudelib.api.menu.MenuContext;
import dev.claudelib.api.menu.MenuDefinition;
import dev.claudelib.api.menu.MenuId;
import dev.claudelib.api.menu.MenuItemDefinition;
import dev.claudelib.api.menu.MenuNotFoundException;
import dev.claudelib.api.menu.MenuService;
import dev.claudelib.api.menu.MenuSession;
import dev.claudelib.api.menu.OpenResult;
import dev.claudelib.api.requirement.RequirementBlock;
import dev.claudelib.api.requirement.RequirementEntry;
import dev.claudelib.core.Core;
import dev.claudelib.core.Ctx;
import dev.claudelib.core.action.ActionRegistryImpl;
import dev.claudelib.core.parse.ErrorSink;
import dev.claudelib.core.parse.MenuParser;
import dev.claudelib.core.util.Sounds;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryView;
import org.bukkit.plugin.Plugin;

/** Menu registry, loading, sessions and opening. Main thread unless noted. */
public final class MenuServiceImpl implements MenuService {

    private static final int MAX_HISTORY = 16;

    private final Core core;
    private final Map<MenuId, MenuDefinition> menus = new LinkedHashMap<>();
    private final Map<UUID, MenuSessionImpl> sessions = new HashMap<>();
    private final Map<Plugin, Set<Path>> directories = new HashMap<>();
    private final CommandRegistrar commands;

    public MenuServiceImpl(Core core) {
        this.core = core;
        this.commands = new CommandRegistrar(core);
    }

    public CommandRegistrar commands() {
        return commands;
    }

    // ---- loading ---------------------------------------------------------------------------

    /** Parsed but not yet registered (parsing may run async; registering happens on the main thread). */
    record Parsed(List<MenuDefinition> menus, LoadResult result) {
    }

    Parsed parseDirectory(Plugin owner, Path directory) {
        List<MenuParser.Outcome> outcomes = new ArrayList<>();
        List<ConfigError> errors = new ArrayList<>();
        if (!Files.isDirectory(directory)) {
            return new Parsed(List.of(), LoadResult.empty());
        }
        List<Path> files;
        try (Stream<Path> walk = Files.walk(directory)) {
            files = walk.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).matches(".*\\.ya?ml"))
                    .sorted().toList();
        } catch (IOException e) {
            ErrorSink sink = new ErrorSink(directory.toString());
            sink.error("", 0, "Cannot list directory: " + e.getMessage(), null);
            return new Parsed(List.of(), new LoadResult(List.of(), sink.errors()));
        }
        for (Path file : files) {
            outcomes.add(core.parser().parse(owner, file));
        }
        return collect(outcomes, errors);
    }

    private Parsed collect(List<MenuParser.Outcome> outcomes, List<ConfigError> errors) {
        Map<MenuId, MenuDefinition> seen = new LinkedHashMap<>();
        for (MenuParser.Outcome o : outcomes) {
            errors.addAll(o.errors());
            if (o.menu().isEmpty()) {
                continue;
            }
            MenuDefinition def = o.menu().get();
            if (seen.containsKey(def.id())) {
                String file = def.source().map(p -> p.getFileName().toString()).orElse(def.id().toString());
                errors.add(new ConfigError(file, 1, "id", ConfigError.Severity.ERROR,
                        "Duplicate menu id '" + def.id().key() + "' (also in "
                                + seen.get(def.id()).source().map(p -> p.getFileName().toString()).orElse("?") + ")",
                        Optional.of("set a unique 'id:'")));
                continue;
            }
            seen.put(def.id(), def);
        }
        return new Parsed(List.copyOf(seen.values()), new LoadResult(List.copyOf(seen.keySet()), errors));
    }

    @Override
    public LoadResult loadDirectory(Plugin owner, Path directory) {
        try {
            Files.createDirectories(directory);
        } catch (IOException e) {
            core.plugin().getLogger().warning("Cannot create " + directory + ": " + e.getMessage());
        }
        directories.computeIfAbsent(owner, k -> new LinkedHashSet<>()).add(directory.toAbsolutePath().normalize());
        Parsed parsed = parseDirectory(owner, directory);
        parsed.menus().forEach(this::register);
        return parsed.result();
    }

    @Override
    public LoadResult loadFile(Plugin owner, Path file) {
        Parsed parsed = collect(List.of(core.parser().parse(owner, file)), new ArrayList<>());
        parsed.menus().forEach(this::register);
        return parsed.result();
    }

    @Override
    public LoadResult validate(Plugin owner, Path file) {
        return collect(List.of(core.parser().parse(owner, file)), new ArrayList<>()).result();
    }

    @Override
    public LoadResult reload(Plugin owner) {
        Set<Path> dirs = directories.getOrDefault(owner, Set.of());
        List<MenuDefinition> defs = new ArrayList<>();
        LoadResult result = LoadResult.empty();
        for (Path dir : dirs) {
            Parsed p = parseDirectory(owner, dir);
            defs.addAll(p.menus());
            result = result.merge(p.result());
        }
        applyReload(owner, new Parsed(defs, result));
        return result;
    }

    /** Async parse + main-thread swap, used by {@code /claudelib reload}. */
    public CompletableFuture<LoadResult> reloadAsync(Plugin owner) {
        Set<Path> dirs = Set.copyOf(directories.getOrDefault(owner, Set.of()));
        CompletableFuture<LoadResult> future = new CompletableFuture<>();
        Bukkit.getScheduler().runTaskAsynchronously(core.plugin(), () -> {
            List<MenuDefinition> defs = new ArrayList<>();
            LoadResult result = LoadResult.empty();
            try {
                for (Path dir : dirs) {
                    Parsed p = parseDirectory(owner, dir);
                    defs.addAll(p.menus());
                    result = result.merge(p.result());
                }
            } catch (RuntimeException e) {
                future.completeExceptionally(e);
                return;
            }
            LoadResult finalResult = result;
            Bukkit.getScheduler().runTask(core.plugin(), () -> {
                applyReload(owner, new Parsed(defs, finalResult));
                future.complete(finalResult);
            });
        });
        return future;
    }

    public Set<Plugin> pluginsWithDirectories() {
        return Set.copyOf(directories.keySet());
    }

    private void applyReload(Plugin owner, Parsed parsed) {
        core.actions().clearCache();
        // Snapshot open sessions of file-based menus of this plugin.
        record Reopen(Player player, MenuId id, MenuContext context, int page, Map<String, String> states) {
        }
        List<Reopen> reopen = new ArrayList<>();
        for (MenuSessionImpl s : new ArrayList<>(sessions.values())) {
            MenuDefinition def = s.menu();
            if (def.owner().equals(owner) && def.source().isPresent()) {
                reopen.add(new Reopen(s.player(), def.id(), s.context(), s.page(), Map.copyOf(s.states())));
                closeSession(s, CloseReason.RELOAD);
            }
        }
        // Drop file-based menus of this plugin, keep Java-registered ones.
        for (MenuDefinition def : new ArrayList<>(menus.values())) {
            if (def.owner().equals(owner) && def.source().isPresent()) {
                menus.remove(def.id());
                commands.unregister(def.id());
            }
        }
        parsed.menus().forEach(this::register);
        Bukkit.getPluginManager().callEvent(new MenuReloadEvent(owner, parsed.result()));
        if (core.config().reopenOnReload()) {
            for (Reopen r : reopen) {
                MenuDefinition def = menus.get(r.id());
                if (def != null && r.player().isOnline()) {
                    openInternal(r.player(), def, r.context(), List.of(),
                            new MenuSessionImpl.HistoryEntry(def, r.context(), r.page(), r.states()));
                }
            }
        }
    }

    // ---- registry --------------------------------------------------------------------------

    @Override
    public void register(MenuDefinition menu) {
        menus.put(menu.id(), menu);
        commands.register(menu);
        validateScriptActions(menu);
    }

    /** Java menus may use string actions; parse them now so mistakes show up at registration. */
    private void validateScriptActions(MenuDefinition menu) {
        List<ClickAction> all = new ArrayList<>(menu.openActions());
        all.addAll(menu.closeActions());
        menu.openRequirement().ifPresent(b -> collect(b, all));
        List<MenuItemDefinition> items = new ArrayList<>(menu.items());
        menu.pagination().flatMap(p -> p.entryTemplate()).ifPresent(items::add);
        for (MenuItemDefinition item : items) {
            item.viewRequirement().ifPresent(b -> collect(b, all));
            item.clickRequirement().ifPresent(b -> collect(b, all));
            for (ClickHandler h : item.handlers().values()) {
                all.addAll(h.actions());
                h.requirement().ifPresent(b -> collect(b, all));
            }
        }
        for (ClickAction a : all) {
            if (a instanceof ScriptAction script) {
                try {
                    core.actions().parse(script.line());
                } catch (ActionRegistryImpl.ActionParseException e) {
                    core.plugin().getLogger().warning("Menu " + menu.id() + ": " + e.getMessage()
                            + e.hint().map(h -> " (" + h + ")").orElse(""));
                }
            }
        }
    }

    private static void collect(RequirementBlock block, List<ClickAction> out) {
        out.addAll(block.denyActions());
        for (RequirementEntry e : block.entries()) {
            out.addAll(e.successActions());
            out.addAll(e.denyActions());
        }
    }

    @Override
    public boolean unregister(MenuId id) {
        MenuDefinition removed = menus.remove(id);
        commands.unregister(id);
        for (MenuSessionImpl s : new ArrayList<>(sessions.values())) {
            if (s.menu().id().equals(id)) {
                closeSession(s, CloseReason.DISABLE);
            }
        }
        return removed != null;
    }

    @Override
    public Optional<MenuDefinition> find(MenuId id) {
        return Optional.ofNullable(menus.get(id));
    }

    /**
     * Resolves {@code plugin:id} exactly, or a bare {@code id}: first in {@code preferredNamespace}
     * (may be {@code null}), then as the only menu with that id across all plugins.
     * Empty if not found, invalid, or the bare id is ambiguous.
     */
    public Optional<MenuDefinition> resolve(String raw, String preferredNamespace) {
        String value = raw.trim().toLowerCase(Locale.ROOT);
        try {
            if (value.indexOf(':') >= 0) {
                return find(MenuId.parse(value));
            }
            if (preferredNamespace != null) {
                Optional<MenuDefinition> own = find(MenuId.parse(value, preferredNamespace));
                if (own.isPresent()) {
                    return own;
                }
            }
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        List<MenuDefinition> matches = menus.values().stream().filter(m -> m.id().key().equals(value)).toList();
        return matches.size() == 1 ? Optional.of(matches.get(0)) : Optional.empty();
    }

    @Override
    public MenuDefinition get(MenuId id) {
        return find(id).orElseThrow(() -> new MenuNotFoundException(id));
    }

    @Override
    public Collection<MenuDefinition> menus() {
        return List.copyOf(menus.values());
    }

    @Override
    public Collection<MenuDefinition> menus(Plugin owner) {
        return menus.values().stream().filter(m -> m.owner().equals(owner)).toList();
    }

    // ---- opening ---------------------------------------------------------------------------

    @Override
    public OpenResult open(Player player, MenuId id) {
        return open(player, id, MenuContext.empty());
    }

    @Override
    public OpenResult open(Player player, MenuId id, MenuContext context) {
        return open(player, get(id), context);
    }

    @Override
    public OpenResult open(Player player, MenuDefinition menu, MenuContext context) {
        if (!Bukkit.isPrimaryThread() || core.guard().active()) {
            Bukkit.getScheduler().runTask(core.plugin(), () -> {
                if (player.isOnline()) {
                    openNow(player, menu, context);
                }
            });
            return OpenResult.SCHEDULED;
        }
        return openNow(player, menu, context);
    }

    private OpenResult openNow(Player player, MenuDefinition menu, MenuContext context) {
        MenuSessionImpl previous = sessions.get(player.getUniqueId());
        List<MenuSessionImpl.HistoryEntry> history = List.of();
        if (previous != null && !previous.isClosed()) {
            List<MenuSessionImpl.HistoryEntry> h = new ArrayList<>(previous.historyEntries());
            h.add(previous.snapshot());
            while (h.size() > MAX_HISTORY) {
                h.remove(0);
            }
            history = h;
        }
        return openInternal(player, menu, context, history, null);
    }

    /** {@code [back]}: reopen the most recent history entry. */
    public void back(MenuSessionImpl session) {
        runSafely(() -> {
            List<MenuSessionImpl.HistoryEntry> h = new ArrayList<>(session.historyEntries());
            if (h.isEmpty()) {
                session.close();
                return;
            }
            MenuSessionImpl.HistoryEntry last = h.remove(h.size() - 1);
            MenuDefinition current = menus.getOrDefault(last.menu().id(), last.menu());
            openInternal(session.player(), current, last.context(), h, last);
        });
    }

    OpenResult openInternal(Player player, MenuDefinition menu, MenuContext context,
                            List<MenuSessionImpl.HistoryEntry> history, MenuSessionImpl.HistoryEntry restore) {
        MenuOpenEvent event = new MenuOpenEvent(player, menu, context);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return OpenResult.CANCELLED;
        }
        Ctx check = Ctx.of(core, player, menu, context, null);
        if (!core.evaluator().test(menu.openRequirement(), check, true)) {
            return OpenResult.DENIED;
        }
        MenuSessionImpl previous = sessions.get(player.getUniqueId());
        MenuSessionImpl session = new MenuSessionImpl(core, player, menu, context, history);
        if (restore != null) {
            session.restore(restore);
        }
        session.create();
        if (previous != null && !previous.isClosed()) {
            previous.markSwitching();
        }
        sessions.put(player.getUniqueId(), session);
        InventoryView view;
        core.guard().enter();
        try {
            view = player.openInventory(session.inventory());
        } finally {
            core.guard().exit();
        }
        if (previous != null && !previous.isClosed()) {
            endSession(previous, CloseReason.SWITCH);
        }
        if (view == null || Holders.of(view.getTopInventory()) != session.holder()) {
            // Another plugin cancelled InventoryOpenEvent.
            sessions.remove(player.getUniqueId(), session);
            session.end();
            return OpenResult.CANCELLED;
        }
        menu.openSound().flatMap(Sounds::parse)
                .ifPresent(s -> player.playSound(s, net.kyori.adventure.sound.Sound.Emitter.self()));
        core.actions().runAll(menu.openActions(), Ctx.of(core, session));
        session.startUpdates();
        session.startAnimation();
        return OpenResult.OPENED;
    }

    // ---- sessions --------------------------------------------------------------------------

    @Override
    public Optional<MenuSession> session(Player player) {
        return Optional.ofNullable(sessions.get(player.getUniqueId()));
    }

    public Optional<MenuSessionImpl> sessionImpl(Player player) {
        return Optional.ofNullable(sessions.get(player.getUniqueId()));
    }

    public Collection<MenuSessionImpl> sessions() {
        return List.copyOf(sessions.values());
    }

    @Override
    public void close(Player player) {
        MenuSessionImpl s = sessions.get(player.getUniqueId());
        if (s != null) {
            s.close();
        }
    }

    @Override
    public void refreshAll(MenuId id) {
        for (MenuSessionImpl s : sessions()) {
            if (s.menu().id().equals(id)) {
                s.refresh();
            }
        }
    }

    /** Runs now, or next tick when inside an inventory event. */
    public void runSafely(Runnable task) {
        if (core.guard().active() || !Bukkit.isPrimaryThread()) {
            Bukkit.getScheduler().runTask(core.plugin(), task);
        } else {
            task.run();
        }
    }

    /** Closes the inventory (if still showing) and ends the session immediately. */
    public void closeSession(MenuSessionImpl s, CloseReason reason) {
        if (s.isClosed()) {
            return;
        }
        s.markSwitching(); // suppress the PLAYER close path from the resulting close event
        Player p = s.player();
        if (Holders.of(p.getOpenInventory().getTopInventory()) == s.holder()) {
            p.closeInventory();
        }
        endSession(s, reason);
    }

    /** Ends a session: runs close actions for PLAYER closes, fires {@link MenuCloseEvent}. Idempotent. */
    public void endSession(MenuSessionImpl s, CloseReason reason) {
        if (!s.end()) {
            return;
        }
        sessions.remove(s.player().getUniqueId(), s);
        if (reason == CloseReason.PLAYER) {
            core.guard().enter();
            try {
                core.actions().runAll(s.menu().closeActions(), Ctx.of(core, s));
            } finally {
                core.guard().exit();
            }
        }
        Bukkit.getPluginManager().callEvent(new MenuCloseEvent(s, reason));
    }

    public void closeAll(CloseReason reason) {
        for (MenuSessionImpl s : sessions()) {
            try {
                closeSession(s, reason);
            } catch (RuntimeException e) {
                core.plugin().getLogger().log(java.util.logging.Level.WARNING,
                        "Closing menu of " + s.player().getName() + " failed", e);
                endSession(s, reason);
            }
        }
    }

    /** Owning plugin disabled: close its sessions and drop its menus and commands. */
    public void unloadPlugin(Plugin plugin) {
        for (MenuSessionImpl s : sessions()) {
            if (s.menu().owner().equals(plugin)) {
                closeSession(s, CloseReason.DISABLE);
            }
        }
        for (MenuDefinition def : new ArrayList<>(menus.values())) {
            if (def.owner().equals(plugin)) {
                menus.remove(def.id());
                commands.unregister(def.id());
            }
        }
        directories.remove(plugin);
    }
}
