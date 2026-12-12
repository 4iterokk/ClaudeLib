package dev.claudelib.core.command;

import dev.claudelib.api.command.Argument;
import dev.claudelib.api.command.ArgumentParseException;
import dev.claudelib.api.command.ClaudeCommand;
import dev.claudelib.api.command.CommandException;
import dev.claudelib.api.command.CommandService;
import dev.claudelib.api.command.SenderType;
import dev.claudelib.core.Core;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** {@link CommandService}: registers {@link ClaudeCommand}s through the CommandMap and dispatches them. */
public final class CommandServiceImpl implements CommandService {

    private final Core core;
    private final Map<String, Registered> registered = new LinkedHashMap<>();
    private final Map<String, Long> cooldowns = new HashMap<>();
    private boolean syncScheduled;

    private record Registered(ClaudeCommand definition, BukkitCommand command) {
    }

    public CommandServiceImpl(Core core) {
        this.core = core;
    }

    private static String key(Plugin owner, String name) {
        return owner.getName().toLowerCase(Locale.ROOT) + ":" + name.toLowerCase(Locale.ROOT);
    }

    // ---- registration -----------------------------------------------------------------------

    @Override
    public ClaudeCommand register(ClaudeCommand command) {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("Commands must be registered on the main thread");
        }
        String key = key(command.owner(), command.name());
        Registered old = registered.remove(key);
        if (old != null) {
            CommandMaps.remove(old.command(), core.plugin().getLogger());
        }
        BukkitCommand cmd = new BukkitCommand(command);
        String prefix = command.owner().getName().toLowerCase(Locale.ROOT);
        if (!Bukkit.getCommandMap().register(prefix, cmd)) {
            core.plugin().getLogger().warning("Command /" + command.name() + " of " + command.owner().getName()
                    + " is already taken; use /" + prefix + ":" + command.name());
        }
        registered.put(key, new Registered(command, cmd));
        scheduleSync();
        return command;
    }

    @Override
    public boolean unregister(Plugin owner, String name) {
        Registered r = registered.remove(key(owner, name));
        if (r == null) {
            return false;
        }
        CommandMaps.remove(r.command(), core.plugin().getLogger());
        scheduleSync();
        return true;
    }

    @Override
    public void unregisterAll(Plugin owner) {
        for (ClaudeCommand c : all(owner)) {
            unregister(owner, c.name());
        }
        String prefix = owner.getName().toLowerCase(Locale.ROOT) + ":";
        cooldowns.keySet().removeIf(k -> k.contains("|" + prefix));
    }

    /** ClaudeLib disable: remove everything. */
    public void unregisterAll() {
        for (Registered r : new ArrayList<>(registered.values())) {
            CommandMaps.remove(r.command(), core.plugin().getLogger());
        }
        registered.clear();
        cooldowns.clear();
    }

    @Override
    public Optional<ClaudeCommand> find(Plugin owner, String name) {
        return Optional.ofNullable(registered.get(key(owner, name))).map(Registered::definition);
    }

    @Override
    public Collection<ClaudeCommand> all(Plugin owner) {
        return registered.values().stream().map(Registered::definition)
                .filter(c -> c.owner().equals(owner)).toList();
    }

    @Override
    public Collection<ClaudeCommand> all() {
        return registered.values().stream().map(Registered::definition).toList();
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

    // ---- dispatch ---------------------------------------------------------------------------

    /** Result of walking subcommands: the node, its path labels, and where its arguments start. */
    private record Walk(ClaudeCommand node, List<String> path, int argStart, boolean denied) {
    }

    private Walk walk(ClaudeCommand root, CommandSender sender, String label, String[] args, int limit) {
        ClaudeCommand node = root;
        List<String> path = new ArrayList<>();
        path.add(label);
        int i = 0;
        while (i < limit && !node.subcommands().isEmpty()) {
            Optional<ClaudeCommand> child = node.subcommand(args[i]);
            if (child.isEmpty()) {
                break;
            }
            if (!canUse(sender, child.get())) {
                return new Walk(child.get(), path, i, true);
            }
            node = child.get();
            path.add(node.name());
            i++;
        }
        return new Walk(node, path, i, false);
    }

    private static boolean canUse(CommandSender sender, ClaudeCommand node) {
        return node.permission().map(sender::hasPermission).orElse(true);
    }

    void dispatch(ClaudeCommand root, CommandSender sender, String label, String[] args) {
        if (!canUse(sender, root)) {
            send(sender, "command-no-permission");
            return;
        }
        Walk walk = walk(root, sender, label, args, args.length);
        if (walk.denied()) {
            send(sender, "command-no-permission");
            return;
        }
        ClaudeCommand node = walk.node();
        String base = "/" + String.join(" ", walk.path());
        if (node.handler().isEmpty()) {
            if (walk.argStart() < args.length) {
                send(sender, "command-unknown-subcommand", "input", args[walk.argStart()], "command", base);
            }
            sendHelp(sender, node, base);
            return;
        }
        if (!node.senders().allows(sender)) {
            send(sender, node.senders() == SenderType.PLAYER ? "command-players-only" : "command-console-only");
            return;
        }
        String usage = usage(node, base);
        Map<String, Object> values = new HashMap<>();
        List<Argument<?>> arguments = node.arguments();
        int i = walk.argStart();
        for (Argument<?> arg : arguments) {
            if (i >= args.length) {
                if (!arg.isOptional()) {
                    send(sender, "command-usage", "usage", usage);
                    return;
                }
                arg.defaultValue(sender).ifPresent(v -> values.put(arg.name(), v));
                continue;
            }
            String input = arg.isGreedy() ? String.join(" ", Arrays.copyOfRange(args, i, args.length)) : args[i];
            i = arg.isGreedy() ? args.length : i + 1;
            try {
                values.put(arg.name(), arg.type().parse(sender, input));
            } catch (ArgumentParseException e) {
                sendParseError(sender, e, arg, input);
                return;
            }
        }
        if (i < args.length) {
            if (!node.subcommands().isEmpty() && arguments.isEmpty()) {
                send(sender, "command-unknown-subcommand", "input", args[i], "command", base);
                sendHelp(sender, node, base);
            } else {
                send(sender, "command-usage", "usage", usage);
            }
            return;
        }
        String cooldownKey = cooldownKey(sender, root, node, walk.path());
        if (cooldownKey != null) {
            Long until = cooldowns.get(cooldownKey);
            long now = System.currentTimeMillis();
            if (until != null && until > now) {
                long tenths = (until - now + 99) / 100;
                send(sender, "command-cooldown", "seconds", (tenths / 10) + "." + (tenths % 10));
                return;
            }
        }
        CommandContextImpl ctx = new CommandContextImpl(this, sender, node, label, List.of(args), usage, base, values);
        try {
            node.handler().get().execute(ctx);
            if (cooldownKey != null) {
                cooldowns.put(cooldownKey, System.currentTimeMillis() + node.cooldownTicks() * 50L);
            }
        } catch (CommandException e) {
            sendException(sender, e);
        } catch (ArgumentParseException e) {
            sender.sendMessage(parseError(e, "", ""));
        } catch (RuntimeException e) {
            node.owner().getLogger().log(Level.SEVERE, "Error in command " + base, e);
            send(sender, "command-error");
        }
    }

    private static String cooldownKey(CommandSender sender, ClaudeCommand root, ClaudeCommand node, List<String> path) {
        if (node.cooldownTicks() <= 0 || !(sender instanceof Entity entity)) {
            return null;
        }
        List<String> names = new ArrayList<>(path);
        names.set(0, root.owner().getName().toLowerCase(Locale.ROOT) + ":" + root.name());
        return entity.getUniqueId() + "|" + String.join(" ", names);
    }

    List<String> complete(ClaudeCommand root, CommandSender sender, String[] args) {
        if (args.length == 0 || !canUse(sender, root)) {
            return List.of();
        }
        int last = args.length - 1;
        Walk walk = walk(root, sender, "", args, last);
        if (walk.denied()) {
            return List.of();
        }
        ClaudeCommand node = walk.node();
        String prefix = args[last];
        Set<String> out = new LinkedHashSet<>();
        if (walk.argStart() == last) {
            for (ClaudeCommand sub : node.subcommands()) {
                if (!sub.hidden() && canUse(sender, sub)) {
                    out.add(sub.name());
                }
            }
        }
        if (node.handler().isPresent() && node.senders().allows(sender)) {
            List<Argument<?>> arguments = node.arguments();
            int index = last - walk.argStart();
            Argument<?> arg = null;
            if (index < arguments.size()) {
                arg = arguments.get(index);
            } else if (!arguments.isEmpty() && arguments.get(arguments.size() - 1).isGreedy()) {
                arg = arguments.get(arguments.size() - 1);
            }
            if (arg != null) {
                try {
                    out.addAll(arg.suggest(sender, prefix));
                } catch (RuntimeException e) {
                    node.owner().getLogger().log(Level.WARNING, "Suggestions of " + arg.name() + " failed", e);
                }
            }
        }
        String lower = prefix.toLowerCase(Locale.ROOT);
        return out.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(lower)).limit(200).toList();
    }

    // ---- messages ---------------------------------------------------------------------------

    String usage(ClaudeCommand node, String base) {
        String args = node.argumentUsage();
        return args.isEmpty() ? base : base + " " + args;
    }

    void sendHelp(CommandSender sender, ClaudeCommand node, String base) {
        send(sender, "command-help-header", "command", base, "description", node.description());
        if (node.handler().isPresent() && node.senders().allows(sender)) {
            send(sender, "command-help-entry", "usage", usage(node, base), "description", node.description());
        }
        for (ClaudeCommand sub : node.subcommands()) {
            if (sub.hidden() || !canUse(sender, sub)) {
                continue;
            }
            String subBase = base + " " + sub.name();
            String text = sub.handler().isPresent() ? usage(sub, subBase) : subBase + " ...";
            send(sender, "command-help-entry", "usage", text, "description", sub.description());
        }
    }

    void send(CommandSender sender, String key, String... placeholders) {
        core.messages().send(sender, key, placeholders);
    }

    void sendException(CommandSender sender, CommandException e) {
        if (e.component().isPresent()) {
            sender.sendMessage(e.component().get());
        } else {
            sender.sendMessage(core.colors().colorize(e.text().orElse("")));
        }
    }

    private void sendParseError(CommandSender sender, ArgumentParseException e, Argument<?> arg, String input) {
        sender.sendMessage(parseError(e, arg.name(), input));
    }

    private Component parseError(ArgumentParseException e, String argument, String input) {
        if (e.key().isPresent()) {
            List<String> ph = new ArrayList<>(List.of("argument", argument, "input", input));
            ph.addAll(e.placeholders());
            return core.messages().get("command-" + e.key().get(), ph.toArray(String[]::new));
        }
        return core.colors().colorize(e.text().orElse(""));
    }

    Component colorize(String text) {
        return core.colors().colorize(text);
    }

    Component message(String key, String... placeholders) {
        return core.messages().get(key, placeholders);
    }

    /** The Bukkit command registered for a root {@link ClaudeCommand}. */
    private final class BukkitCommand extends Command {
        private final ClaudeCommand root;

        BukkitCommand(ClaudeCommand root) {
            // mutable: SimpleCommandMap removes aliases it could not register
            super(root.name(), root.description(), "/" + root.name(), new ArrayList<>(root.aliases()));
            this.root = root;
            root.permission().ifPresent(this::setPermission);
        }

        @Override
        public boolean execute(CommandSender sender, String label, String[] args) {
            if (!root.owner().isEnabled()) {
                return true;
            }
            dispatch(root, sender, label, args);
            return true;
        }

        @Override
        public List<String> tabComplete(CommandSender sender, String alias, String[] args) {
            if (!root.owner().isEnabled()) {
                return List.of();
            }
            return complete(root, sender, args);
        }
    }
}
