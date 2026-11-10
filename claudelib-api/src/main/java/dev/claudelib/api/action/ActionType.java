package dev.claudelib.api.action;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * A fully described action type: key, flags, argument handling and handler. Register it with
 * {@link ActionRegistry#register(org.bukkit.plugin.Plugin, ActionType)}.
 *
 * <pre>{@code
 * // YAML: "[claudeduels:heal] 10 -silent"
 * api.actions().register(this, ActionType.builder("heal")
 *         .description("Heals the player")
 *         .flag(ActionFlag.toggle("silent", "No chat message", "s"))
 *         .handler(ctx -> {
 *             double amount = ctx.args().word(0).flatMap(ActionArgs::parseDouble).orElse(20.0);
 *             heal(ctx.player(), amount);
 *             if (!ctx.args().has("silent")) {
 *                 ctx.player().sendMessage(ctx.text("<green>Healed!"));
 *             }
 *         })
 *         .build());
 * }</pre>
 *
 * Declared flags are removed from the text <em>before</em> placeholders are resolved, so a
 * placeholder value can never inject a flag. Flag values are resolved with command sanitizing.
 */
public final class ActionType {

    /**
     * How the positional text ({@link ActionContext#argument()}, {@link ActionArgs#text()}) is
     * prepared before the handler runs.
     *
     * <pre>{@code ActionType.builder("say").argument(ActionType.ArgumentMode.COMMAND); }</pre>
     */
    public enum ArgumentMode {
        /** Placeholders resolved; substituted values lose {@code ;}, newlines and a leading {@code /}. */
        COMMAND,
        /** Placeholders resolved as-is (default). */
        PLAIN,
        /**
         * Text left unresolved; the handler formats it with {@link ActionContext#text(String)}, which
         * resolves placeholders with MiniMessage escaping. Use for chat / title / bossbar text.
         */
        TEMPLATE
    }

    private final String key;
    private final String usage;
    private final String description;
    private final List<ActionFlag> flags;
    private final ArgumentMode argumentMode;
    private final ClickAction handler;

    private ActionType(Builder b) {
        this.key = b.key;
        this.usage = b.usage;
        this.description = b.description;
        this.flags = List.copyOf(b.flags);
        this.argumentMode = b.argumentMode;
        this.handler = Objects.requireNonNull(b.handler, "handler");
    }

    /**
     * New builder.
     *
     * <pre>{@code ActionType.builder("heal").handler(ctx -> ...).build(); }</pre>
     *
     * @param key key without namespace, {@code [a-z0-9_-]+}
     * @return builder
     */
    public static Builder builder(String key) {
        return new Builder(key);
    }

    /**
     * Simple type without flags (what {@link ActionRegistry#register(org.bukkit.plugin.Plugin, String, ClickAction, String)} creates).
     *
     * <pre>{@code ActionType t = ActionType.simple("heal", ctx -> heal(ctx.player()), "[x:heal]"); }</pre>
     *
     * @param key     key
     * @param handler handler
     * @param usage   usage
     * @return type
     */
    public static ActionType simple(String key, ClickAction handler, String usage) {
        return builder(key).usage(usage).handler(handler).build();
    }

    /** @return key without namespace */
    public String key() {
        return key;
    }

    /** @return usage text (generated from the flags if not set) */
    public String usage() {
        return usage;
    }

    /** @return description */
    public String description() {
        return description;
    }

    /** @return declared flags */
    public List<ActionFlag> flags() {
        return flags;
    }

    /** @return positional text handling */
    public ArgumentMode argumentMode() {
        return argumentMode;
    }

    /** @return handler */
    public ClickAction handler() {
        return handler;
    }

    /**
     * Finds a declared flag by name or alias.
     *
     * <pre>{@code type.flag("p").map(ActionFlag::name); // Optional[pitch] }</pre>
     *
     * @param written name as written (case-insensitive)
     * @return flag
     */
    public Optional<ActionFlag> flag(String written) {
        String l = written.toLowerCase(Locale.ROOT);
        return flags.stream().filter(f -> f.matches(l)).findFirst();
    }

    /**
     * Splits raw (unresolved) arguments into text and declared flags. Without declared flags, the
     * whole text stays positional.
     *
     * <pre>{@code type.split("hello -p:2").flag("pitch"); }</pre>
     *
     * @param raw raw argument text
     * @return arguments with canonical flag names
     */
    public ActionArgs split(String raw) {
        if (flags.isEmpty()) {
            return ActionArgs.of(raw == null ? "" : raw.trim(), java.util.Map.of());
        }
        return ActionArgs.parse(raw, w -> flag(w).map(ActionFlag::name));
    }

    @Override
    public String toString() {
        return "ActionType[" + key + "]";
    }

    /**
     * Builder for {@link ActionType}.
     *
     * <pre>{@code ActionType.builder("heal").flag(ActionFlag.toggle("silent", "")).handler(h).build(); }</pre>
     */
    public static final class Builder {
        private final String key;
        private String usage;
        private String description = "";
        private final List<ActionFlag> flags = new ArrayList<>();
        private ArgumentMode argumentMode = ArgumentMode.PLAIN;
        private ClickAction handler;

        private Builder(String key) {
            this.key = Objects.requireNonNull(key, "key").toLowerCase(Locale.ROOT);
        }

        /** @param usage usage line, e.g. {@code "[x:heal] [amount] -silent"} @return this */
        public Builder usage(String usage) {
            this.usage = usage;
            return this;
        }

        /** @param description one-line description @return this */
        public Builder description(String description) {
            this.description = description == null ? "" : description;
            return this;
        }

        /**
         * Adds a flag.
         *
         * @param flag flag
         * @return this
         * @throws IllegalArgumentException if a name or alias is already used
         */
        public Builder flag(ActionFlag flag) {
            for (ActionFlag f : flags) {
                if (f.matches(flag.name()) || flag.aliases().stream().anyMatch(f::matches)
                        || flag.matches(f.name()) || f.aliases().stream().anyMatch(flag::matches)) {
                    throw new IllegalArgumentException("Flag " + flag.usage() + " clashes with " + f.usage());
                }
            }
            flags.add(flag);
            return this;
        }

        /** @param flags flags @return this */
        public Builder flags(ActionFlag... flags) {
            for (ActionFlag f : flags) {
                flag(f);
            }
            return this;
        }

        /** @param mode positional text handling (default {@link ArgumentMode#PLAIN}) @return this */
        public Builder argument(ArgumentMode mode) {
            this.argumentMode = Objects.requireNonNull(mode, "mode");
            return this;
        }

        /** @param handler what the action does @return this */
        public Builder handler(ClickAction handler) {
            this.handler = handler;
            return this;
        }

        /** @return the type */
        public ActionType build() {
            if (usage == null || usage.isBlank()) {
                StringBuilder sb = new StringBuilder("[").append(key).append("] [text]");
                flags.forEach(f -> sb.append(' ').append(f.usage()));
                usage = sb.toString();
            }
            return new ActionType(this);
        }
    }
}
