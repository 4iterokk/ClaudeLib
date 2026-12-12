package dev.claudelib.core.command;

import dev.claudelib.api.command.Argument;
import dev.claudelib.api.command.ClaudeCommand;
import dev.claudelib.api.command.CommandContext;
import dev.claudelib.api.command.CommandException;
import dev.claudelib.api.command.Flag;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** {@link CommandContext} for one execution. */
final class CommandContextImpl implements CommandContext {

    private final CommandServiceImpl service;
    private final CommandSender sender;
    private final ClaudeCommand node;
    private final String label;
    private final List<String> rawArgs;
    private final String usage;
    private final String base;
    private final Map<String, Object> values;
    private final Map<String, Object> flags;

    CommandContextImpl(CommandServiceImpl service, CommandSender sender, ClaudeCommand node, String label,
                       List<String> rawArgs, String usage, String base, Map<String, Object> values,
                       Map<String, Object> flags) {
        this.service = service;
        this.sender = sender;
        this.node = node;
        this.label = label;
        this.rawArgs = rawArgs;
        this.usage = usage;
        this.base = base;
        this.values = values;
        this.flags = flags;
    }

    @Override
    public CommandSender sender() {
        return sender;
    }

    @Override
    public Player player() {
        if (sender instanceof Player p) {
            return p;
        }
        throw new CommandException(service.message("command-players-only"));
    }

    @Override
    public Plugin plugin() {
        return node.owner();
    }

    @Override
    public ClaudeCommand command() {
        return node;
    }

    @Override
    public String label() {
        return label;
    }

    @Override
    public List<String> rawArgs() {
        return rawArgs;
    }

    @Override
    public String usage() {
        return usage;
    }

    private Argument<?> declared(String name) {
        for (Argument<?> a : node.arguments()) {
            if (a.name().equals(name)) {
                return a;
            }
        }
        throw new IllegalArgumentException("Command " + base + " has no argument '" + name + "'");
    }

    @Override
    public <T> T get(Argument<T> argument) {
        return find(argument).orElseThrow(() -> new IllegalStateException(
                "Argument '" + argument.name() + "' was omitted and has no default; use find(...)"));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> Optional<T> find(Argument<T> argument) {
        Objects.requireNonNull(argument, "argument");
        declared(argument.name());
        return Optional.ofNullable((T) values.get(argument.name()));
    }

    @Override
    public <T> T get(String name, Class<T> type) {
        return find(name, type).orElseThrow(() -> new IllegalStateException(
                "Argument '" + name + "' was omitted and has no default; use find(...)"));
    }

    @Override
    public <T> Optional<T> find(String name, Class<T> type) {
        declared(name);
        Object v = values.get(name);
        if (v == null) {
            return Optional.empty();
        }
        if (!type.isInstance(v)) {
            throw new IllegalArgumentException("Argument '" + name + "' is " + v.getClass().getName()
                    + ", not " + type.getName());
        }
        return Optional.of(type.cast(v));
    }

    private void declaredFlag(Flag<?> flag) {
        Objects.requireNonNull(flag, "flag");
        if (node.flag(flag.name()).isEmpty()) {
            throw new IllegalArgumentException("Command " + base + " has no flag -" + flag.name());
        }
    }

    @Override
    public boolean has(Flag<?> flag) {
        declaredFlag(flag);
        return flags.containsKey(flag.name());
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> Optional<T> find(Flag<T> flag) {
        declaredFlag(flag);
        return Optional.ofNullable((T) flags.get(flag.name()));
    }

    @Override
    public void reply(String text) {
        sender.sendMessage(service.colorize(text));
    }

    @Override
    public void reply(Component message) {
        sender.sendMessage(message);
    }

    @Override
    public void fail(String text) {
        throw new CommandException(text);
    }

    @Override
    public void sendUsage() {
        service.send(sender, "command-usage", "usage", usage);
    }

    @Override
    public void sendHelp() {
        service.sendHelp(sender, node, base);
    }
}
