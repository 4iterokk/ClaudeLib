package dev.claudelib.api.action;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * A flag accepted by an {@link ActionType}, written {@code -name:value} (or {@code -alias:value}) in
 * an action line. Values are type-checked when the menu loads, unless they contain placeholders.
 *
 * <pre>{@code
 * ActionFlag pitch = ActionFlag.decimal("pitch", "Sound pitch 0.5..2", "p");   // -p:1.5 / -pitch:1.5
 * ActionFlag silent = ActionFlag.toggle("silent", "No message", "s");          // -silent / -s
 * }</pre>
 *
 * @param name        canonical name, {@code [a-z][a-z0-9_-]*}
 * @param type        value type
 * @param description one-line description (shown by {@code /claudelib dump-registry})
 * @param aliases     other accepted names
 */
public record ActionFlag(String name, Type type, String description, List<String> aliases) {

    private static final Pattern NAME = Pattern.compile("[a-z][a-z0-9_-]*");

    /**
     * Value type of an {@link ActionFlag}.
     *
     * <pre>{@code ActionFlag.of("times", ActionFlag.Type.INTEGER, "Repeat count"); }</pre>
     */
    public enum Type {
        /** Any text. */
        TEXT,
        /** Whole number. */
        INTEGER,
        /** Decimal number. */
        DECIMAL,
        /** Duration: {@code 40} ticks, {@code 2s}, {@code 500ms}, {@code 1m}. Read with {@link ActionArgs#ticks}. */
        DURATION,
        /** Bare switch {@code -name}; {@code -name:false} turns it off. */
        SWITCH
    }

    public ActionFlag {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        description = description == null ? "" : description;
        name = name.toLowerCase(Locale.ROOT);
        if (!NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid flag name '" + name + "', expected [a-z][a-z0-9_-]*");
        }
        aliases = aliases == null ? List.of() : aliases.stream().map(a -> {
            String l = a.toLowerCase(Locale.ROOT);
            if (!NAME.matcher(l).matches()) {
                throw new IllegalArgumentException("Invalid flag alias '" + a + "'");
            }
            return l;
        }).toList();
    }

    /**
     * Flag of any type.
     *
     * <pre>{@code ActionFlag.of("times", ActionFlag.Type.INTEGER, "Repeat count", "t"); }</pre>
     *
     * @param name        name
     * @param type        type
     * @param description description
     * @param aliases     aliases
     * @return flag
     */
    public static ActionFlag of(String name, Type type, String description, String... aliases) {
        return new ActionFlag(name, type, description, List.of(aliases));
    }

    /**
     * Text flag. <pre>{@code ActionFlag.text("id", "Bar id"); }</pre>
     *
     * @param name name @param description description @param aliases aliases @return flag
     */
    public static ActionFlag text(String name, String description, String... aliases) {
        return of(name, Type.TEXT, description, aliases);
    }

    /**
     * Integer flag. <pre>{@code ActionFlag.integer("amplifier", "Level - 1", "a"); }</pre>
     *
     * @param name name @param description description @param aliases aliases @return flag
     */
    public static ActionFlag integer(String name, String description, String... aliases) {
        return of(name, Type.INTEGER, description, aliases);
    }

    /**
     * Decimal flag. <pre>{@code ActionFlag.decimal("volume", "Volume", "v"); }</pre>
     *
     * @param name name @param description description @param aliases aliases @return flag
     */
    public static ActionFlag decimal(String name, String description, String... aliases) {
        return of(name, Type.DECIMAL, description, aliases);
    }

    /**
     * Duration flag. <pre>{@code ActionFlag.duration("duration", "How long", "d"); }</pre>
     *
     * @param name name @param description description @param aliases aliases @return flag
     */
    public static ActionFlag duration(String name, String description, String... aliases) {
        return of(name, Type.DURATION, description, aliases);
    }

    /**
     * Switch flag. <pre>{@code ActionFlag.toggle("all", "Every online player"); }</pre>
     *
     * @param name name @param description description @param aliases aliases @return flag
     */
    public static ActionFlag toggle(String name, String description, String... aliases) {
        return of(name, Type.SWITCH, description, aliases);
    }

    /**
     * Whether {@code written} is this flag's name or an alias.
     *
     * @param written lower-case name as written
     * @return match
     */
    public boolean matches(String written) {
        return name.equals(written) || aliases.contains(written);
    }

    /**
     * Checks a literal value against {@link #type()}.
     *
     * <pre>{@code ActionFlag.integer("n", "").validate("abc"); // Optional["expects a whole number"] }</pre>
     *
     * @param value value (placeholders already excluded by the caller)
     * @return problem, empty if valid
     */
    public Optional<String> validate(String value) {
        boolean ok = switch (type) {
            case TEXT -> true;
            case INTEGER -> ActionArgs.parseInt(value).isPresent();
            case DECIMAL -> ActionArgs.parseDouble(value).isPresent();
            case DURATION -> ActionArgs.parseTicks(value).isPresent();
            case SWITCH -> ActionArgs.parseBoolean(value).isPresent();
        };
        if (ok) {
            return Optional.empty();
        }
        return Optional.of(switch (type) {
            case INTEGER -> "expects a whole number";
            case DECIMAL -> "expects a number";
            case DURATION -> "expects a duration such as 40, 2s, 500ms or 1m";
            case SWITCH -> "is a switch: write -" + name + " (or -" + name + ":false)";
            default -> "is invalid";
        });
    }

    /** @return usage form, e.g. {@code -pitch|-p:<decimal>} */
    public String usage() {
        StringBuilder sb = new StringBuilder("-").append(name);
        aliases.forEach(a -> sb.append("|-").append(a));
        if (type != Type.SWITCH) {
            sb.append(":<").append(type.name().toLowerCase(Locale.ROOT)).append('>');
        }
        return sb.toString();
    }
}
