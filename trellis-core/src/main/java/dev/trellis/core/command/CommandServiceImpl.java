package dev.trellis.core.command;

import dev.trellis.api.command.Argument;
import dev.trellis.api.command.ArgumentParseException;
import dev.trellis.api.command.ArgumentTypes;
import dev.trellis.api.command.TrellisCommand;
import dev.trellis.api.command.CommandException;
import dev.trellis.api.command.CommandService;
import dev.trellis.api.command.Flag;
import dev.trellis.api.command.SenderType;
import dev.trellis.core.Core;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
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

/** {@link CommandService}: registers {@link TrellisCommand}s through the CommandMap and dispatches them. */
public final class CommandServiceImpl implements CommandService {

    private final Core core;
    private final Map<String, Registered> registered = new LinkedHashMap<>();
    private final Map<String, Long> cooldowns = new HashMap<>();
    private boolean syncScheduled;

    private record Registered(TrellisCommand definition, BukkitCommand command) {
    }

    public CommandServiceImpl(Core core) {
        this.core = core;
    }

    private static String key(Plugin owner, String name) {
        return owner.getName().toLowerCase(Locale.ROOT) + ":" + name.toLowerCase(Locale.ROOT);
    }

    // ---- registration -----------------------------------------------------------------------

    @Override
    public TrellisCommand register(TrellisCommand command) {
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
        for (TrellisCommand c : all(owner)) {
            unregister(owner, c.name());
        }
        String prefix = owner.getName().toLowerCase(Locale.ROOT) + ":";
        cooldowns.keySet().removeIf(k -> k.contains("|" + prefix));
    }

    /** Trellis disable: remove everything. */
    public void unregisterAll() {
        for (Registered r : new ArrayList<>(registered.values())) {
            CommandMaps.remove(r.command(), core.plugin().getLogger());
        }
        registered.clear();
        cooldowns.clear();
    }

    @Override
    public Optional<TrellisCommand> find(Plugin owner, String name) {
        return Optional.ofNullable(registered.get(key(owner, name))).map(Registered::definition);
    }

    @Override
    public Collection<TrellisCommand> all(Plugin owner) {
        return registered.values().stream().map(Registered::definition)
                .filter(c -> c.owner().equals(owner)).toList();
    }

    @Override
    public Collection<TrellisCommand> all() {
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
    private record Walk(TrellisCommand node, List<String> path, int argStart, boolean denied) {
    }

    private Walk walk(TrellisCommand root, CommandSender sender, String label, String[] args, int limit) {
        TrellisCommand node = root;
        List<String> path = new ArrayList<>();
        path.add(label);
        int i = 0;
        while (i < limit && !node.subcommands().isEmpty()) {
            Optional<TrellisCommand> child = node.subcommand(args[i]);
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

    private static boolean canUse(CommandSender sender, TrellisCommand node) {
        return node.permission().map(sender::hasPermission).orElse(true);
    }

    void dispatch(TrellisCommand root, CommandSender sender, String label, String[] args) {
        if (!canUse(sender, root)) {
            send(sender, "command-no-permission");
            return;
        }
        Walk walk = walk(root, sender, label, args, args.length);
        if (walk.denied()) {
            send(sender, "command-no-permission");
            return;
        }
        TrellisCommand node = walk.node();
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
        // trailing flags: -silent, -s, -days:7 (only flags declared on this node)
        Map<String, Object> flagValues = new HashMap<>();
        int end = args.length;
        while (end > walk.argStart()) {
            FlagToken token = flagToken(node, args[end - 1]);
            if (token == null) {
                break;
            }
            Flag<?> flag = token.flag();
            if (flag.permission().isPresent() && !sender.hasPermission(flag.permission().get())) {
                send(sender, "command-flag-no-permission", "flag", flag.name());
                return;
            }
            Object value;
            try {
                value = flagValue(sender, flag, token.value());
            } catch (ArgumentParseException e) {
                sender.sendMessage(parseError(e, "-" + flag.name(), token.value() == null ? "" : token.value()));
                return;
            }
            if (value == null) {
                send(sender, "command-flag-missing-value", "flag", flag.name(), "usage", flag.usage());
                return;
            }
            flagValues.putIfAbsent(flag.name(), value);   // scanning right to left: the last one wins
            end--;
        }
        flagValues.values().removeIf(Boolean.FALSE::equals);
        Map<String, Object> values = new HashMap<>();
        List<Argument<?>> arguments = node.arguments();
        int i = walk.argStart();
        for (Argument<?> arg : arguments) {
            if (i >= end) {
                if (!arg.isOptional()) {
                    send(sender, "command-usage", "usage", usage);
                    return;
                }
                arg.defaultValue(sender).ifPresent(v -> values.put(arg.name(), v));
                continue;
            }
            String input = arg.isGreedy() ? String.join(" ", Arrays.copyOfRange(args, i, end)) : args[i];
            i = arg.isGreedy() ? end : i + 1;
            try {
                values.put(arg.name(), arg.type().parse(sender, input));
            } catch (ArgumentParseException e) {
                sendParseError(sender, e, arg, input);
                return;
            }
        }
        if (i < end) {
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
        CommandContextImpl ctx = new CommandContextImpl(this, sender, node, label, List.of(args), usage, base, values, flagValues);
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

    /** {@code -name} or {@code -name:value} matching a flag of the node. */
    private record FlagToken(Flag<?> flag, String value) {
    }

    private static FlagToken flagToken(TrellisCommand node, String token) {
        if (node.flags().isEmpty() || token.length() < 2 || token.charAt(0) != '-') {
            return null;
        }
        String body = token.substring(1);
        int colon = body.indexOf(':');
        String label = colon < 0 ? body : body.substring(0, colon);
        String value = colon < 0 ? null : body.substring(colon + 1);
        return node.flag(label).map(f -> new FlagToken(f, value)).orElse(null);
    }

    /** Parsed flag value; {@code null} = value flag without a value. */
    private static Object flagValue(CommandSender sender, Flag<?> flag, String value) {
        if (flag.isSwitch()) {
            return value == null ? Boolean.TRUE : ArgumentTypes.bool().parse(sender, value);
        }
        if (value == null || value.isEmpty()) {
            return null;
        }
        return flag.type().orElseThrow().parse(sender, value);
    }

    private static String cooldownKey(CommandSender sender, TrellisCommand root, TrellisCommand node, List<String> path) {
        if (node.cooldownTicks() <= 0 || !(sender instanceof Entity entity)) {
            return null;
        }
        List<String> names = new ArrayList<>(path);
        names.set(0, root.owner().getName().toLowerCase(Locale.ROOT) + ":" + root.name());
        return entity.getUniqueId() + "|" + String.join(" ", names);
    }

    List<String> complete(TrellisCommand root, CommandSender sender, String[] args) {
        if (args.length == 0 || !canUse(sender, root)) {
            return List.of();
        }
        int last = args.length - 1;
        Walk walk = walk(root, sender, "", args, last);
        if (walk.denied()) {
            return List.of();
        }
        TrellisCommand node = walk.node();
        String prefix = args[last];
        Set<String> out = new LinkedHashSet<>();
        if (walk.argStart() == last) {
            for (TrellisCommand sub : node.subcommands()) {
                if (!sub.hidden() && canUse(sender, sub)) {
                    out.add(sub.name());
                }
            }
        }
        if (node.handler().isPresent() && node.senders().allows(sender)) {
            // flags already typed at the end (before the token being completed)
            Set<String> usedFlags = new HashSet<>();
            int end = last;
            while (end > walk.argStart()) {
                FlagToken token = flagToken(node, args[end - 1]);
                if (token == null) {
                    break;
                }
                usedFlags.add(token.flag().name());
                end--;
            }
            List<Argument<?>> arguments = node.arguments();
            int index = end - walk.argStart();
            boolean greedyLast = !arguments.isEmpty() && arguments.get(arguments.size() - 1).isGreedy();
            boolean flagsStarted = end < last;
            if (prefix.startsWith("-") || flagsStarted || (index >= arguments.size() && !greedyLast)) {
                out.addAll(flagSuggestions(sender, node, prefix, usedFlags));
            }
            Argument<?> arg = null;
            if (!flagsStarted) {
                if (index < arguments.size()) {
                    arg = arguments.get(index);
                } else if (greedyLast) {
                    arg = arguments.get(arguments.size() - 1);
                }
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

    private static List<String> flagSuggestions(CommandSender sender, TrellisCommand node, String prefix,
                                                Set<String> used) {
        List<String> out = new ArrayList<>();
        int colon = prefix.indexOf(':');
        if (prefix.startsWith("-") && colon > 0) {
            Optional<Flag<?>> flag = node.flag(prefix.substring(1, colon));
            if (flag.isPresent() && canUse(sender, flag.get())) {
                String head = prefix.substring(0, colon + 1);
                String typed = prefix.substring(colon + 1);
                List<String> values = flag.get().isSwitch() ? List.of("true", "false")
                        : flag.get().type().orElseThrow().suggest(sender, typed);
                values.forEach(v -> out.add(head + v));
            }
            return out;
        }
        for (Flag<?> f : node.flags()) {
            if (!used.contains(f.name()) && canUse(sender, f)) {
                out.add(f.isSwitch() ? "-" + f.name() : "-" + f.name() + ":");
            }
        }
        return out;
    }

    private static boolean canUse(CommandSender sender, Flag<?> flag) {
        return flag.permission().map(sender::hasPermission).orElse(true);
    }

    // ---- messages ---------------------------------------------------------------------------

    String usage(TrellisCommand node, String base) {
        String args = node.argumentUsage();
        return args.isEmpty() ? base : base + " " + args;
    }

    void sendHelp(CommandSender sender, TrellisCommand node, String base) {
        send(sender, "command-help-header", "command", base, "description", node.description());
        if (node.handler().isPresent() && node.senders().allows(sender)) {
            send(sender, "command-help-entry", "usage", usage(node, base), "description", node.description());
        }
        for (TrellisCommand sub : node.subcommands()) {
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

    /** The Bukkit command registered for a root {@link TrellisCommand}. */
    private final class BukkitCommand extends Command {
        private final TrellisCommand root;

        BukkitCommand(TrellisCommand root) {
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
