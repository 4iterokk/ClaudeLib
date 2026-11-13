package dev.claudelib.core.menu;

import dev.claudelib.api.menu.MenuDefinition;
import dev.claudelib.api.menu.MenuId;
import dev.claudelib.core.Core;
import dev.claudelib.core.action.BuiltinActions;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** Registers {@code open_command}s dynamically through the server's CommandMap. */
public final class CommandRegistrar {

    private final Core core;
    private final Map<MenuId, List<MenuCommand>> registered = new HashMap<>();
    private boolean syncScheduled;

    public CommandRegistrar(Core core) {
        this.core = core;
    }

    public void register(MenuDefinition def) {
        unregister(def.id());
        if (!def.registerCommand() || def.openCommands().isEmpty()) {
            return;
        }
        CommandMap map = Bukkit.getCommandMap();
        List<MenuCommand> list = new ArrayList<>();
        for (String name : def.openCommands()) {
            MenuCommand cmd = new MenuCommand(name, def.id());
            boolean primary = map.register(def.id().namespace(), cmd);
            if (!primary) {
                core.plugin().getLogger().warning("Command /" + name + " of menu " + def.id()
                        + " is already taken; use /" + def.id().namespace() + ":" + name);
            }
            list.add(cmd);
        }
        registered.put(def.id(), list);
        scheduleSync();
    }

    public void unregister(MenuId id) {
        List<MenuCommand> list = registered.remove(id);
        if (list == null) {
            return;
        }
        CommandMap map = Bukkit.getCommandMap();
        Map<String, Command> known = map.getKnownCommands();
        for (MenuCommand cmd : list) {
            // Some forks (e.g. Leaf) return a map whose iterators don't support remove(),
            // so collect the keys first and remove them via Map#remove.
            List<String> keys = new ArrayList<>();
            for (Map.Entry<String, Command> e : known.entrySet()) {
                if (e.getValue() == cmd) {
                    keys.add(e.getKey());
                }
            }
            for (String key : keys) {
                try {
                    known.remove(key, cmd);
                } catch (UnsupportedOperationException ex) {
                    core.plugin().getLogger().fine("Could not remove command /" + key + ": " + ex);
                }
            }
            cmd.unregister(map);
        }
        scheduleSync();
    }

    public void unregisterAll() {
        for (MenuId id : new ArrayList<>(registered.keySet())) {
            unregister(id);
        }
    }

    public Map<MenuId, List<String>> snapshot() {
        Map<MenuId, List<String>> out = new HashMap<>();
        registered.forEach((k, v) -> out.put(k, v.stream().map(Command::getName).toList()));
        return out;
    }

    private void scheduleSync() {
        if (syncScheduled || !core.plugin().isEnabled()) {
            return;
        }
        syncScheduled = true;
        Bukkit.getScheduler().runTask(core.plugin(), () -> {
            syncScheduled = false;
            Bukkit.getOnlinePlayers().forEach(Player::updateCommands);
        });
    }

    private final class MenuCommand extends Command {
        private final MenuId id;

        MenuCommand(String name, MenuId id) {
            super(name, "Opens menu " + id, "/" + name, List.of());
            this.id = id;
        }

        @Override
        public boolean execute(CommandSender sender, String label, String[] args) {
            if (!(sender instanceof Player player)) {
                core.messages().send(sender, "players-only");
                return true;
            }
            Optional<MenuDefinition> def = core.menus().find(id);
            if (def.isEmpty()) {
                core.messages().send(sender, "menu-not-found", "menu", id.toString());
                return true;
            }
            MenuDefinition menu = def.get();
            if (args.length < menu.args().size()) {
                if (menu.argsUsageMessage().isPresent()) {
                    player.sendMessage(core.text().parse(menu.argsUsageMessage().get(),
                            dev.claudelib.core.Ctx.of(core, player, menu, dev.claudelib.api.menu.MenuContext.empty(), null),
                            menu.textFormat().orElse(core.config().defaultTextFormat())));
                } else {
                    core.messages().send(sender, "args-usage", "usage", "/" + label + " "
                            + String.join(" ", menu.args().stream().map(a -> "<" + a + ">").toList()));
                }
                return true;
            }
            core.menus().open(player, menu, BuiltinActions.argsContext(menu, args));
            return true;
        }

        @Override
        public List<String> tabComplete(CommandSender sender, String alias, String[] args) {
            Optional<MenuDefinition> def = core.menus().find(id);
            if (def.isEmpty() || args.length > def.get().args().size()) {
                return List.of();
            }
            String prefix = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
        }
    }
}
