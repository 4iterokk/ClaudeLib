package dev.trellis.api.command;

import dev.trellis.api.Trellis;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.bukkit.plugin.Plugin;

/**
 * Immutable command (or subcommand) definition: the one way plugins built on Trellis declare commands.
 * Trellis registers it, checks permissions and sender type, parses typed {@link Argument}s, generates
 * help/usage, tab-completes and applies cooldowns, all with messages from Trellis's {@code messages.yml}.
 *
 * <pre>{@code
 * static final Argument<Player> TARGET = Argument.player("target");
 * static final Argument<Integer> ROUNDS = Argument.integer("rounds", 1, 10).optional(3);
 *
 * TrellisCommand.builder(this, "duel")
 *         .aliases("d")
 *         .description("Duel commands")
 *         .permission("duels.use")
 *         .subcommand(TrellisCommand.sub("challenge")
 *                 .description("Challenge a player")
 *                 .playerOnly()
 *                 .argument(TARGET)
 *                 .argument(ROUNDS)
 *                 .executes(ctx -> duels.challenge(ctx.player(), ctx.get(TARGET), ctx.get(ROUNDS))))
 *         .subcommand(TrellisCommand.sub("accept").playerOnly().executes(ctx -> duels.accept(ctx.player())))
 *         .register();
 * }</pre>
 *
 * A node without an executor shows its help. A node's permission is required together with all its
 * parents' permissions. {@link Flag}s ({@code -silent}, {@code -days:7}) are typed at the end.
 */
public final class TrellisCommand {

    private final Plugin owner;
    private final String name;
    private final List<String> aliases;
    private final String description;
    private final String permission;
    private final SenderType senders;
    private final List<Argument<?>> arguments;
    private final List<Flag<?>> flags;
    private final CommandHandler handler;
    private final List<TrellisCommand> subcommands;
    private final int cooldownTicks;
    private final boolean hidden;
    private final String usage;

    private TrellisCommand(Builder b, Plugin owner) {
        this.owner = owner;
        this.name = b.name;
        this.aliases = List.copyOf(b.aliases);
        this.description = b.description;
        this.permission = b.permission;
        this.senders = b.senders;
        this.arguments = List.copyOf(b.arguments);
        this.flags = List.copyOf(b.flags);
        this.handler = b.handler;
        this.subcommands = b.subcommands.stream().map(s -> s.build(owner)).toList();
        this.cooldownTicks = b.cooldownTicks;
        this.hidden = b.hidden;
        this.usage = b.usage;
    }

    /**
     * Builder for a top-level command.
     *
     * <pre>{@code TrellisCommand.builder(this, "spawn").playerOnly().executes(ctx -> teleport(ctx.player())).register(); }</pre>
     *
     * @param owner owning plugin (fallback prefix {@code /owner:name}; unregistered when it disables)
     * @param name  command name, no spaces
     * @return builder
     */
    public static Builder builder(Plugin owner, String name) {
        return new Builder(Objects.requireNonNull(owner, "owner"), name);
    }

    /**
     * Builder for a subcommand; pass it to {@link Builder#subcommand(Builder)}.
     *
     * <pre>{@code TrellisCommand.sub("reload").permission("duels.admin").executes(ctx -> reload()); }</pre>
     *
     * @param name subcommand name, no spaces
     * @return builder
     */
    public static Builder sub(String name) {
        return new Builder(null, name);
    }

    /** @return owning plugin */
    public Plugin owner() {
        return owner;
    }

    /** @return lower-case name */
    public String name() {
        return name;
    }

    /** @return lower-case aliases */
    public List<String> aliases() {
        return aliases;
    }

    /** @return description, may be empty */
    public String description() {
        return description;
    }

    /** @return permission of this node */
    public Optional<String> permission() {
        return Optional.ofNullable(permission);
    }

    /** @return allowed senders */
    public SenderType senders() {
        return senders;
    }

    /** @return arguments, in order */
    public List<Argument<?>> arguments() {
        return arguments;
    }

    /** @return flags accepted at the end of this node's arguments */
    public List<Flag<?>> flags() {
        return flags;
    }

    /**
     * Flag of this node by name or alias (without the dash).
     *
     * <pre>{@code ban.flag("s").ifPresent(f -> ...); }</pre>
     *
     * @param label name or alias
     * @return the flag
     */
    public Optional<Flag<?>> flag(String label) {
        return flags.stream().filter(f -> f.matches(label)).findFirst();
    }

    /** @return executor; empty for pure parent nodes (they show help) */
    public Optional<CommandHandler> handler() {
        return Optional.ofNullable(handler);
    }

    /** @return subcommands, in order */
    public List<TrellisCommand> subcommands() {
        return subcommands;
    }

    /** @return per-sender cooldown in ticks, {@code 0} = none */
    public int cooldownTicks() {
        return cooldownTicks;
    }

    /** @return whether help and tab completion hide this node */
    public boolean hidden() {
        return hidden;
    }

    /** @return custom usage text replacing the generated argument list */
    public Optional<String> customUsage() {
        return Optional.ofNullable(usage);
    }

    /**
     * Whether {@code label} is this node's name or an alias (case-insensitive).
     *
     * <pre>{@code if (cmd.matches("d")) { ... } }</pre>
     *
     * @param label label
     * @return match
     */
    public boolean matches(String label) {
        String l = label.toLowerCase(Locale.ROOT);
        return name.equals(l) || aliases.contains(l);
    }

    /**
     * Direct subcommand by name or alias.
     *
     * <pre>{@code duel.subcommand("accept").ifPresent(...); }</pre>
     *
     * @param label name or alias
     * @return subcommand
     */
    public Optional<TrellisCommand> subcommand(String label) {
        return subcommands.stream().filter(s -> s.matches(label)).findFirst();
    }

    /**
     * Generated argument part of the usage ({@code <target> [rounds] [-silent]}); {@link #customUsage()}
     * replaces the positional part, flags are always appended.
     *
     * <pre>{@code String args = cmd.argumentUsage(); }</pre>
     *
     * @return usage
     */
    public String argumentUsage() {
        List<String> parts = new ArrayList<>();
        if (usage != null) {
            parts.add(usage);
        } else {
            arguments.forEach(a -> parts.add(a.usage()));
        }
        flags.forEach(f -> parts.add(f.usage()));
        return String.join(" ", parts.stream().filter(p -> !p.isEmpty()).toList());
    }

    @Override
    public String toString() {
        return "TrellisCommand[" + (owner == null ? "?" : owner.getName()) + ":" + name + "]";
    }

    /**
     * Builder for {@link TrellisCommand}. Validated on {@link #build()}.
     *
     * <pre>{@code TrellisCommand.builder(this, "ping").executes(ctx -> ctx.reply("Pong")).register(); }</pre>
     */
    public static final class Builder {
        private final Plugin owner;
        private final String name;
        private final List<String> aliases = new ArrayList<>();
        private String description = "";
        private String permission;
        private SenderType senders = SenderType.ANY;
        private final List<Argument<?>> arguments = new ArrayList<>();
        private final List<Flag<?>> flags = new ArrayList<>();
        private CommandHandler handler;
        private final List<Builder> subcommands = new ArrayList<>();
        private int cooldownTicks;
        private boolean hidden;
        private String usage;

        private Builder(Plugin owner, String name) {
            Objects.requireNonNull(name, "name");
            String n = name.toLowerCase(Locale.ROOT);
            if (n.isBlank() || n.chars().anyMatch(c -> Character.isWhitespace(c) || c == ':' || c == '/')) {
                throw new IllegalArgumentException("Invalid command name: '" + name + "'");
            }
            this.owner = owner;
            this.name = n;
        }

        /** @param aliases alternative names @return this */
        public Builder aliases(String... aliases) {
            for (String a : aliases) {
                this.aliases.add(Objects.requireNonNull(a, "alias").toLowerCase(Locale.ROOT));
            }
            return this;
        }

        /** @param description shown in help @return this */
        public Builder description(String description) {
            this.description = description == null ? "" : description;
            return this;
        }

        /** @param permission required permission (plus all parents') @return this */
        public Builder permission(String permission) {
            this.permission = permission;
            return this;
        }

        /** @param senders allowed senders @return this */
        public Builder senders(SenderType senders) {
            this.senders = Objects.requireNonNull(senders, "senders");
            return this;
        }

        /** Same as {@code senders(SenderType.PLAYER)}. @return this */
        public Builder playerOnly() {
            return senders(SenderType.PLAYER);
        }

        /** Same as {@code senders(SenderType.CONSOLE)}. @return this */
        public Builder consoleOnly() {
            return senders(SenderType.CONSOLE);
        }

        /**
         * Adds an argument. Required arguments come before optional ones; a greedy argument is last.
         *
         * <pre>{@code builder.argument(Argument.player("target")).argument(Argument.integer("amount").optional(1)); }</pre>
         *
         * @param argument argument
         * @return this
         */
        public Builder argument(Argument<?> argument) {
            arguments.add(Objects.requireNonNull(argument, "argument"));
            return this;
        }

        /** @param arguments arguments, in order @return this */
        public Builder arguments(Argument<?>... arguments) {
            Arrays.stream(arguments).forEach(this::argument);
            return this;
        }

        /**
         * Adds a flag, typed at the end of the command: {@code -silent}, {@code -s}, {@code -days:7}.
         *
         * <pre>{@code builder.flag(Flag.of("silent").aliases("s")); // /ban Steve griefing -s }</pre>
         *
         * @param flag flag
         * @return this
         */
        public Builder flag(Flag<?> flag) {
            flags.add(Objects.requireNonNull(flag, "flag"));
            return this;
        }

        /** @param flags flags @return this */
        public Builder flags(Flag<?>... flags) {
            Arrays.stream(flags).forEach(this::flag);
            return this;
        }

        /** @param handler executor @return this */
        public Builder executes(CommandHandler handler) {
            this.handler = Objects.requireNonNull(handler, "handler");
            return this;
        }

        /** @param sub subcommand from {@link TrellisCommand#sub(String)} @return this */
        public Builder subcommand(Builder sub) {
            Objects.requireNonNull(sub, "sub");
            if (sub.owner != null) {
                throw new IllegalArgumentException("Use TrellisCommand.sub(name) for subcommands");
            }
            subcommands.add(sub);
            return this;
        }

        /** @param ticks per-sender cooldown after a successful run (players only), {@code 0} = none @return this */
        public Builder cooldownTicks(int ticks) {
            if (ticks < 0) {
                throw new IllegalArgumentException("cooldown < 0");
            }
            this.cooldownTicks = ticks;
            return this;
        }

        /** Hides this node from help and tab completion (it still runs). @return this */
        public Builder hidden() {
            this.hidden = true;
            return this;
        }

        /** @param usage text replacing the generated argument usage, e.g. {@code "<x> <y> <z>"} @return this */
        public Builder usage(String usage) {
            this.usage = usage;
            return this;
        }

        /**
         * Builds the definition without registering it.
         *
         * <pre>{@code TrellisCommand cmd = builder.build(); Trellis.api().commands().register(cmd); }</pre>
         *
         * @return immutable command
         * @throws IllegalStateException    if called on a {@link TrellisCommand#sub(String)} builder
         * @throws IllegalArgumentException if the definition is invalid
         */
        public TrellisCommand build() {
            if (owner == null) {
                throw new IllegalStateException("Subcommand '" + name + "' is built by its parent; call build() on the root");
            }
            return build(owner);
        }

        /**
         * Builds and registers the command ({@code Trellis.api().commands().register(build())}).
         *
         * <pre>{@code TrellisCommand.builder(this, "spawn").executes(ctx -> spawn(ctx.player())).register(); }</pre>
         *
         * @return the registered command
         */
        public TrellisCommand register() {
            return Trellis.api().commands().register(build());
        }

        private TrellisCommand build(Plugin root) {
            validate();
            return new TrellisCommand(this, root);
        }

        private static List<String> concat(String first, List<String> rest) {
            List<String> out = new ArrayList<>();
            out.add(first);
            out.addAll(rest);
            return out;
        }

        private void validate() {
            if (handler == null && subcommands.isEmpty()) {
                throw new IllegalArgumentException("Command '" + name + "' has neither executes(...) nor subcommands");
            }
            Set<String> argNames = new HashSet<>();
            boolean sawOptional = false;
            for (int i = 0; i < arguments.size(); i++) {
                Argument<?> a = arguments.get(i);
                if (!argNames.add(a.name())) {
                    throw new IllegalArgumentException("Command '" + name + "': duplicate argument " + a.name());
                }
                if (a.isGreedy() && i != arguments.size() - 1) {
                    throw new IllegalArgumentException("Command '" + name + "': greedy argument " + a.name() + " must be last");
                }
                if (a.isOptional()) {
                    sawOptional = true;
                } else if (sawOptional) {
                    throw new IllegalArgumentException("Command '" + name + "': required argument " + a.name()
                            + " after an optional one");
                }
            }
            Set<String> flagLabels = new HashSet<>();
            for (Flag<?> f : flags) {
                for (String l : concat(f.name(), f.aliases())) {
                    if (!flagLabels.add(l)) {
                        throw new IllegalArgumentException("Command '" + name + "': duplicate flag -" + l);
                    }
                }
            }
            Set<String> labels = new HashSet<>();
            for (Builder s : subcommands) {
                if (!labels.add(s.name)) {
                    throw new IllegalArgumentException("Command '" + name + "': duplicate subcommand " + s.name);
                }
                for (String a : s.aliases) {
                    if (!labels.add(a)) {
                        throw new IllegalArgumentException("Command '" + name + "': duplicate subcommand alias " + a);
                    }
                }
            }
        }
    }
}
