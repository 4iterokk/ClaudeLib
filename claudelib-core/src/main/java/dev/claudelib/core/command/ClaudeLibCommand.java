package dev.claudelib.core.command;

import dev.claudelib.api.menu.ConfigError;
import dev.claudelib.api.menu.LoadResult;
import dev.claudelib.api.menu.MenuDefinition;
import dev.claudelib.api.menu.MenuId;
import dev.claudelib.core.ClaudeLibPlugin;
import dev.claudelib.core.Core;
import dev.claudelib.core.RegistryDumper;
import dev.claudelib.core.action.BuiltinActions;
import dev.claudelib.core.menu.MenuSessionImpl;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** {@code /claudelib <reload|open|list|validate|dump-registry|debug>}. */
public final class ClaudeLibCommand implements TabExecutor {

    private static final List<String> SUBS = List.of("reload", "open", "list", "validate", "dump-registry", "debug");

    private final Core core;

    public ClaudeLibCommand(Core core) {
        this.core = core;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || !SUBS.contains(args[0].toLowerCase(Locale.ROOT))) {
            core.messages().send(sender, "help", "label", label);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (!sender.hasPermission("claudelib.admin") && !sender.hasPermission("claudelib.command." + sub)) {
            core.messages().send(sender, "no-permission");
            return true;
        }
        String[] rest = Arrays.copyOfRange(args, 1, args.length);
        switch (sub) {
            case "reload" -> reload(sender, rest);
            case "open" -> open(sender, rest);
            case "list" -> list(sender, rest);
            case "validate" -> validate(sender, rest);
            case "dump-registry" -> dump(sender);
            case "debug" -> debug(sender, rest);
            default -> core.messages().send(sender, "help", "label", label);
        }
        return true;
    }

    private void reload(CommandSender sender, String[] args) {
        List<Plugin> targets = new ArrayList<>();
        if (args.length > 0) {
            Plugin p = Bukkit.getPluginManager().getPlugin(args[0]);
            if (p == null) {
                core.messages().send(sender, "plugin-not-found", "plugin", args[0]);
                return;
            }
            targets.add(p);
        } else {
            ((ClaudeLibPlugin) core.plugin()).reloadSettings();
            targets.addAll(core.menus().pluginsWithDirectories());
        }
        boolean all = args.length == 0;
        AtomicInteger menus = new AtomicInteger();
        AtomicInteger problems = new AtomicInteger();
        AtomicInteger plugins = new AtomicInteger();
        List<CompletableFuture<?>> pending = new ArrayList<>();
        for (Plugin p : targets) {
            pending.add(core.menus().reloadAsync(p).handle((result, error) -> {
                if (error == null) {
                    menus.addAndGet(result.loaded().size());
                    problems.addAndGet(result.errors().size());
                    plugins.incrementAndGet();
                }
                Bukkit.getScheduler().runTask(core.plugin(), () -> {
                    if (error != null) {
                        core.messages().send(sender, "reload-failed", "plugin", p.getName(), "error", String.valueOf(error));
                        return;
                    }
                    core.messages().send(sender, "reload-done", "plugin", p.getName(),
                            "count", String.valueOf(result.loaded().size()),
                            "errors", String.valueOf(result.errors().size()));
                    printErrors(sender, result);
                });
                return null;
            }));
        }
        if (targets.isEmpty()) {
            core.messages().send(sender, "reload-config");
        } else if (all) {
            // Runs after every per-plugin message above was scheduled, so it is printed last.
            CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).whenComplete((v, e) ->
                    Bukkit.getScheduler().runTask(core.plugin(), () -> core.messages().send(sender, "reload-total",
                            "count", String.valueOf(menus.get()),
                            "plugins", String.valueOf(plugins.get()),
                            "errors", String.valueOf(problems.get()))));
        }
    }

    private void open(CommandSender sender, String[] args) {
        if (args.length == 0) {
            core.messages().send(sender, "usage", "usage", "/claudelib open <plugin:menu> [player] [args...]");
            return;
        }
        Optional<MenuDefinition> def = findMenu(args[0]);
        if (def.isEmpty()) {
            core.messages().send(sender, "menu-not-found", "menu", args[0]);
            return;
        }
        Player target = null;
        int argStart = 1;
        if (args.length > 1) {
            target = Bukkit.getPlayerExact(args[1]);
            if (target != null) {
                argStart = 2;
            }
        }
        if (target == null) {
            if (sender instanceof Player p) {
                target = p;
            } else {
                core.messages().send(sender, "player-not-found", "player", args.length > 1 ? args[1] : "-");
                return;
            }
        }
        String[] values = Arrays.copyOfRange(args, argStart, args.length);
        var result = core.menus().open(target, def.get(), BuiltinActions.argsContext(def.get(), values));
        core.messages().send(sender, "opened", "menu", def.get().id().toString(), "player", target.getName(),
                "result", result.name());
    }

    private void list(CommandSender sender, String[] args) {
        String filter = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : null;
        List<MenuDefinition> defs = core.menus().menus().stream()
                .filter(m -> filter == null || m.id().namespace().equals(filter))
                .sorted(Comparator.comparing(m -> m.id().toString())).toList();
        core.messages().send(sender, "list-header", "count", String.valueOf(defs.size()));
        for (MenuDefinition m : defs) {
            core.messages().send(sender, "list-entry", "menu", m.id().toString(),
                    "source", m.source().map(p -> p.getFileName().toString()).orElse("java"),
                    "commands", m.openCommands().isEmpty() ? "-" : "/" + String.join(", /", m.openCommands()));
        }
    }

    private void validate(CommandSender sender, String[] args) {
        if (args.length == 0) {
            core.messages().send(sender, "usage", "usage", "/claudelib validate <plugin:menu|path/to/file.yml>");
            return;
        }
        String arg = String.join(" ", args);
        Path file;
        Plugin owner;
        Optional<MenuDefinition> def = arg.contains(":") && !arg.contains("/") && !arg.contains("\\")
                ? findMenu(arg) : Optional.empty();
        if (def.isPresent()) {
            if (def.get().source().isEmpty()) {
                core.messages().send(sender, "validate-java", "menu", def.get().id().toString());
                return;
            }
            file = def.get().source().get();
            owner = def.get().owner();
        } else {
            Path plugins = core.plugin().getDataFolder().getParentFile().toPath().toAbsolutePath().normalize();
            file = plugins.resolve(arg).toAbsolutePath().normalize();
            if (!file.startsWith(plugins) || !Files.isRegularFile(file)) {
                core.messages().send(sender, "file-not-found", "file", arg);
                return;
            }
            owner = ownerOf(plugins, file);
        }
        LoadResult result = core.menus().validate(owner, file);
        if (result.errors().isEmpty()) {
            core.messages().send(sender, "validate-ok", "file", file.getFileName().toString());
        } else {
            core.messages().send(sender, "validate-header", "file", file.getFileName().toString(),
                    "count", String.valueOf(result.errors().size()));
            printErrors(sender, result);
        }
    }

    private Plugin ownerOf(Path plugins, Path file) {
        Path rel = plugins.relativize(file);
        if (rel.getNameCount() > 1) {
            String folder = rel.getName(0).toString();
            for (Plugin p : Bukkit.getPluginManager().getPlugins()) {
                if (p.getDataFolder().getName().equalsIgnoreCase(folder)) {
                    return p;
                }
            }
        }
        return core.plugin();
    }

    private void dump(CommandSender sender) {
        try {
            Path out = RegistryDumper.write(core);
            core.messages().send(sender, "dump-done", "file", out.toString());
        } catch (IOException e) {
            core.messages().send(sender, "dump-failed", "error", e.getMessage());
        }
    }

    private void debug(CommandSender sender, String[] args) {
        Player target = args.length > 0 ? Bukkit.getPlayerExact(args[0]) : sender instanceof Player p ? p : null;
        if (target == null) {
            core.messages().send(sender, "player-not-found", "player", args.length > 0 ? args[0] : "-");
            return;
        }
        Optional<MenuSessionImpl> s = core.menus().sessionImpl(target);
        if (s.isEmpty()) {
            core.messages().send(sender, "debug-none", "player", target.getName());
            return;
        }
        MenuSessionImpl session = s.get();
        core.messages().send(sender, "debug", "player", target.getName(),
                "menu", session.menu().id().toString(),
                "page", session.page() + "/" + session.maxPage(),
                "state", session.states().toString(),
                "args", session.context().args().toString(),
                "history", session.history().toString());
    }

    private void printErrors(CommandSender sender, LoadResult result) {
        for (ConfigError e : result.errors()) {
            core.messages().send(sender, e.severity() == ConfigError.Severity.ERROR ? "error-line" : "warning-line",
                    "error", e.toString());
        }
    }

    private Optional<MenuDefinition> findMenu(String raw) {
        try {
            return core.menus().find(MenuId.parse(raw.toLowerCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(SUBS.stream().filter(s -> sender.hasPermission("claudelib.admin")
                    || sender.hasPermission("claudelib.command." + s)), args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            return switch (sub) {
                case "open", "validate" -> filter(core.menus().menus().stream().map(m -> m.id().toString()), args[1]);
                case "reload", "list" -> filter(core.menus().menus().stream().map(m -> m.owner().getName())
                        .distinct(), args[1]);
                case "debug" -> filter(Bukkit.getOnlinePlayers().stream().map(Player::getName), args[1]);
                default -> List.of();
            };
        }
        if (args.length == 3 && sub.equals("open")) {
            return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName), args[2]);
        }
        return List.of();
    }

    private static List<String> filter(Stream<String> options, String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        return options.filter(o -> o.toLowerCase(Locale.ROOT).startsWith(p)).sorted().toList();
    }
}
