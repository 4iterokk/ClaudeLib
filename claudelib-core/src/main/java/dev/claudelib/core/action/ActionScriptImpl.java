package dev.claudelib.core.action;

import dev.claudelib.api.action.ActionContext;
import dev.claudelib.api.action.ActionScript;
import dev.claudelib.api.menu.ConfigError;
import dev.claudelib.api.menu.MenuContext;
import dev.claudelib.core.Ctx;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Compiled action lines usable outside menus. */
final class ActionScriptImpl implements ActionScript {

    private final ActionRegistryImpl registry;
    private final Plugin owner;
    private final List<String> lines;
    private final List<CompiledAction> actions;
    private final List<ConfigError> errors;

    private ActionScriptImpl(ActionRegistryImpl registry, Plugin owner, List<String> lines,
                             List<CompiledAction> actions, List<ConfigError> errors) {
        this.registry = registry;
        this.owner = owner;
        this.lines = lines;
        this.actions = actions;
        this.errors = errors;
    }

    static ActionScriptImpl compile(ActionRegistryImpl registry, Plugin owner, List<String> lines) {
        Objects.requireNonNull(owner, "owner");
        List<String> copy = List.copyOf(lines);
        List<CompiledAction> actions = new ArrayList<>();
        List<ConfigError> errors = new ArrayList<>();
        String file = owner.getName();
        for (int i = 0; i < copy.size(); i++) {
            String path = "actions[" + i + "]";
            try {
                CompiledAction a = registry.parse(copy.get(i));
                if (!a.isKnown()) {
                    errors.add(new ConfigError(file, 0, path, ConfigError.Severity.WARNING,
                            "Action [" + a.key() + "] is not registered (yet)",
                            Optional.of("it will be looked up when it runs")));
                }
                for (String w : a.warnings()) {
                    errors.add(new ConfigError(file, 0, path, ConfigError.Severity.WARNING, w, Optional.empty()));
                }
                actions.add(a);
            } catch (ActionRegistryImpl.ActionParseException e) {
                errors.add(new ConfigError(file, 0, path, ConfigError.Severity.ERROR, e.getMessage(), e.hint()));
            }
        }
        return new ActionScriptImpl(registry, owner, copy, List.copyOf(actions), List.copyOf(errors));
    }

    @Override
    public List<String> lines() {
        return lines;
    }

    @Override
    public List<ConfigError> errors() {
        return errors;
    }

    @Override
    public boolean valid() {
        return errors.stream().noneMatch(e -> e.severity() == ConfigError.Severity.ERROR);
    }

    @Override
    public void run(Player player, MenuContext context) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(context, "context");
        if (!Bukkit.isPrimaryThread()) {
            Bukkit.getScheduler().runTask(registry.core().plugin(), () -> run(player, context));
            return;
        }
        if (!player.isOnline() || actions.isEmpty()) {
            return;
        }
        Ctx ctx = Ctx.of(registry.core(), player, registry.standaloneMenu(owner), context, null);
        registry.runAll(actions, ctx);
    }

    @Override
    public void execute(ActionContext ctx) {
        if (!(ctx instanceof Ctx c)) {
            throw new IllegalArgumentException("Foreign ActionContext implementation");
        }
        if (!registry.runAll(actions, c)) {
            throw new ActionAbortException("nested action script stopped"); // stop the surrounding list too
        }
    }

    @Override
    public String toString() {
        return "ActionScript" + lines;
    }
}
