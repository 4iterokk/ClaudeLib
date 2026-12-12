package dev.claudelib.api.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * A command flag typed at the <b>end</b> of a command, after the positional arguments — the same
 * syntax as action flags: {@code -name} / {@code -alias} for a switch, {@code -name:value} for a value.
 * Only flags declared on the command node are recognised; any other {@code -word} stays a normal argument.
 * Immutable: {@link #aliases} and {@link #permission} return copies.
 *
 * <pre>{@code
 * static final Flag<Boolean> SILENT = Flag.of("silent").aliases("s").permission("bans.silent");
 * static final Flag<Integer> DAYS = Flag.value("days", ArgumentTypes.integer(1, 365));
 *
 * // /ban Steve griefing -silent -days:7
 * ClaudeCommand.builder(this, "ban")
 *         .arguments(Argument.player("player"), Argument.greedyString("reason"))
 *         .flags(SILENT, DAYS)
 *         .executes(ctx -> bans.ban(ctx.get(PLAYER), ctx.get(REASON), ctx.has(SILENT), ctx.find(DAYS)));
 * }</pre>
 *
 * @param <T> value type ({@link Boolean} for switches)
 */
public final class Flag<T> {

    private static final Pattern NAME = Pattern.compile("[a-z][a-z0-9_-]*");

    private final String name;
    private final List<String> aliases;
    private final ArgumentType<T> type;
    private final String permission;
    private final String description;

    private Flag(String name, List<String> aliases, ArgumentType<T> type, String permission, String description) {
        this.name = name;
        this.aliases = aliases;
        this.type = type;
        this.permission = permission;
        this.description = description;
    }

    /**
     * Switch flag: {@code -silent} sets it, {@code -silent:false} clears it. Read with
     * {@link CommandContext#has(Flag)}.
     *
     * <pre>{@code static final Flag<Boolean> SILENT = Flag.of("silent").aliases("s"); }</pre>
     *
     * @param name name, {@code [a-z][a-z0-9_-]*}
     * @return switch flag
     */
    public static Flag<Boolean> of(String name) {
        return new Flag<>(checkName(name), List.of(), null, null, "");
    }

    /**
     * Value flag: {@code -name:value}, parsed with {@code type}. Read with {@link CommandContext#find(Flag)}.
     *
     * <pre>{@code static final Flag<Integer> DAYS = Flag.value("days", ArgumentTypes.integer(1, 365)); }</pre>
     *
     * @param name name, {@code [a-z][a-z0-9_-]*}
     * @param type value type (greedy types read only the rest of the flag token)
     * @param <T>  value type
     * @return value flag
     */
    public static <T> Flag<T> value(String name, ArgumentType<T> type) {
        return new Flag<>(checkName(name), List.of(), Objects.requireNonNull(type, "type"), null, "");
    }

    private static String checkName(String name) {
        Objects.requireNonNull(name, "name");
        String n = name.toLowerCase(Locale.ROOT);
        if (!NAME.matcher(n).matches()) {
            throw new IllegalArgumentException("Invalid flag name '" + name + "', expected [a-z][a-z0-9_-]*");
        }
        return n;
    }

    /**
     * Adds aliases, e.g. {@code -s} for {@code -silent}.
     *
     * <pre>{@code Flag.of("silent").aliases("s", "quiet"); }</pre>
     *
     * @param aliases aliases, {@code [a-z][a-z0-9_-]*}
     * @return copy
     */
    public Flag<T> aliases(String... aliases) {
        List<String> list = new ArrayList<>(this.aliases);
        for (String a : aliases) {
            list.add(checkName(a));
        }
        return new Flag<>(name, List.copyOf(list), type, permission, description);
    }

    /**
     * Permission needed to use the flag ({@code command-flag-no-permission} otherwise).
     *
     * <pre>{@code Flag.of("silent").permission("bans.silent"); }</pre>
     *
     * @param permission permission node
     * @return copy
     */
    public Flag<T> permission(String permission) {
        return new Flag<>(name, aliases, type, permission, description);
    }

    /**
     * Description shown in {@code registry.json}.
     *
     * <pre>{@code Flag.of("silent").description("Do not broadcast the ban"); }</pre>
     *
     * @param description text
     * @return copy
     */
    public Flag<T> description(String description) {
        return new Flag<>(name, aliases, type, permission, description == null ? "" : description);
    }

    /** @return canonical name */
    public String name() {
        return name;
    }

    /** @return aliases */
    public List<String> aliases() {
        return aliases;
    }

    /** @return value type; empty for switches */
    public Optional<ArgumentType<T>> type() {
        return Optional.ofNullable(type);
    }

    /** @return whether this is a switch ({@code -name}) rather than a value flag */
    public boolean isSwitch() {
        return type == null;
    }

    /** @return required permission */
    public Optional<String> permission() {
        return Optional.ofNullable(permission);
    }

    /** @return description, may be empty */
    public String description() {
        return description;
    }

    /**
     * Whether {@code label} (without the dash) is the name or an alias, case-insensitive.
     *
     * <pre>{@code SILENT.matches("s"); // true }</pre>
     *
     * @param label label
     * @return match
     */
    public boolean matches(String label) {
        String l = label.toLowerCase(Locale.ROOT);
        return name.equals(l) || aliases.contains(l);
    }

    /**
     * Usage token: {@code [-silent]} or {@code [-days:<integer>]}.
     *
     * <pre>{@code SILENT.usage(); // "[-silent]" }</pre>
     *
     * @return usage token
     */
    public String usage() {
        return isSwitch() ? "[-" + name + "]" : "[-" + name + ":<" + type.name() + ">]";
    }

    @Override
    public String toString() {
        return usage();
    }
}
