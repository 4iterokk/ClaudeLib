package dev.claudelib.api.action;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parsed arguments of an action line: positional text plus {@code -flag:value} / {@code -switch} flags.
 *
 * <p>Flag syntax: {@code -name:value}, {@code -name=value}, {@code --name:value}, a bare {@code -name}
 * (a switch, value {@code "true"}), and quoted values {@code -text:"two words"}. A token starting with
 * {@code \-} is literal text ({@code \-p:1} becomes {@code -p:1}). Negative numbers such as {@code -5}
 * are text, because a flag name starts with a letter.
 *
 * <pre>{@code
 * // YAML: "[sound] entity.player.levelup -v:0.5 -p:2"
 * ActionArgs args = ctx.args();
 * String key = args.text();                 // "entity.player.levelup"
 * float volume = args.decimal("v", 1);      // 0.5
 * float pitch = args.decimal("p", 1);       // 2.0
 * boolean all = args.has("all");            // false
 * }</pre>
 *
 * Flag names are case-insensitive. For action types that declare flags ({@link ActionType}),
 * aliases are already mapped to the canonical name ({@code -p} and {@code -pitch} both read as
 * {@code args.flag("pitch")} when declared with alias {@code p}).
 */
public final class ActionArgs {

    private static final Pattern FLAG = Pattern.compile("^--?([a-zA-Z][a-zA-Z0-9_-]*)(?:[:=](.*))?$", Pattern.DOTALL);
    private static final Pattern DURATION = Pattern.compile("^(\\d+(?:\\.\\d+)?)\\s*(ms|t|s|m|h)?$");
    private static final ActionArgs EMPTY = new ActionArgs("", Map.of(), List.of());

    private final String text;
    private final Map<String, String> flags;
    private final List<String> ignoredFlags;

    private ActionArgs(String text, Map<String, String> flags, List<String> ignoredFlags) {
        this.text = text;
        this.flags = flags;
        this.ignoredFlags = ignoredFlags;
    }

    /**
     * Empty arguments.
     *
     * <pre>{@code ActionArgs none = ActionArgs.empty(); }</pre>
     *
     * @return empty arguments
     */
    public static ActionArgs empty() {
        return EMPTY;
    }

    /**
     * Arguments from parts.
     *
     * <pre>{@code ActionArgs a = ActionArgs.of("hello", Map.of("pitch", "2")); }</pre>
     *
     * @param text  positional text
     * @param flags flag name → value ({@code "true"} for switches)
     * @return arguments
     */
    public static ActionArgs of(String text, Map<String, String> flags) {
        Map<String, String> copy = new LinkedHashMap<>();
        flags.forEach((k, v) -> copy.put(k.toLowerCase(Locale.ROOT), Objects.requireNonNull(v, "flag value")));
        return new ActionArgs(Objects.requireNonNull(text, "text"), Collections.unmodifiableMap(copy), List.of());
    }

    /**
     * Lenient parse: every flag-shaped token becomes a flag.
     *
     * <pre>{@code ActionArgs.parse("hello world -silent -times:3").integer("times", 1); // 3 }</pre>
     *
     * @param raw raw argument text
     * @return arguments
     */
    public static ActionArgs parse(String raw) {
        return parse(raw, name -> Optional.of(name));
    }

    /**
     * Parse that only accepts some flag names. Flag-shaped tokens that {@code names} does not accept
     * stay in the text and are listed in {@link #ignoredFlags()}.
     *
     * <pre>{@code
     * ActionArgs a = ActionArgs.parse("-5 coins -p:2", n -> n.equals("p") ? Optional.of("pitch") : Optional.empty());
     * a.text();          // "-5 coins"
     * a.flag("pitch");   // Optional[2]
     * }</pre>
     *
     * @param raw   raw argument text
     * @param names maps a written (lower-case) flag name to its canonical name, empty if not accepted
     * @return arguments
     */
    public static ActionArgs parse(String raw, Function<String, Optional<String>> names) {
        if (raw == null || raw.isBlank()) {
            return EMPTY;
        }
        StringBuilder text = new StringBuilder();
        Map<String, String> flags = new LinkedHashMap<>();
        List<String> ignored = new ArrayList<>();
        int i = 0;
        int n = raw.length();
        boolean pendingSpace = false;
        while (i < n) {
            if (Character.isWhitespace(raw.charAt(i))) {
                int start = i;
                while (i < n && Character.isWhitespace(raw.charAt(i))) {
                    i++;
                }
                if (text.length() > 0) {
                    pendingSpace = true;
                    // keep original inner whitespace (e.g. double spaces in messages)
                    text.append(raw, start, i);
                }
                continue;
            }
            int start = i;
            int end = tokenEnd(raw, i);
            String token = raw.substring(start, end);
            i = end;
            if (token.startsWith("\\-")) {
                text.append(token.substring(1));
                pendingSpace = false;
                continue;
            }
            Matcher m = FLAG.matcher(token);
            if (m.matches()) {
                String written = m.group(1).toLowerCase(Locale.ROOT);
                Optional<String> canonical = names.apply(written);
                if (canonical.isPresent()) {
                    String value = m.group(2) == null ? "true" : unquote(m.group(2));
                    flags.put(canonical.get().toLowerCase(Locale.ROOT), value);
                    // drop the whitespace that preceded this flag
                    if (pendingSpace) {
                        trimTrailingWhitespace(text);
                    }
                    pendingSpace = false;
                    continue;
                }
                ignored.add(token);
            }
            text.append(token);
            pendingSpace = false;
        }
        trimTrailingWhitespace(text);
        return new ActionArgs(text.toString(), Collections.unmodifiableMap(flags), List.copyOf(ignored));
    }

    private static int tokenEnd(String raw, int i) {
        int n = raw.length();
        boolean quoted = false;
        char quote = 0;
        while (i < n) {
            char c = raw.charAt(i);
            if (quoted) {
                if (c == '\\' && i + 1 < n) {
                    i += 2;
                    continue;
                }
                if (c == quote) {
                    quoted = false;
                }
            } else if (Character.isWhitespace(c)) {
                return i;
            } else if ((c == '"' || c == '\'') && i > 0 && (raw.charAt(i - 1) == ':' || raw.charAt(i - 1) == '=')) {
                quoted = true;
                quote = c;
            }
            i++;
        }
        return n;
    }

    private static String unquote(String value) {
        if (value.length() >= 2) {
            char f = value.charAt(0);
            if ((f == '"' || f == '\'') && value.charAt(value.length() - 1) == f) {
                return value.substring(1, value.length() - 1).replace("\\" + f, String.valueOf(f));
            }
        }
        return value;
    }

    private static void trimTrailingWhitespace(StringBuilder sb) {
        int len = sb.length();
        while (len > 0 && Character.isWhitespace(sb.charAt(len - 1))) {
            len--;
        }
        sb.setLength(len);
    }

    // ---- access ----------------------------------------------------------------------------

    /**
     * Positional text with flags removed ({@code "entity.player.levelup"} for
     * {@code "entity.player.levelup -p:2"}).
     *
     * @return text, never null
     */
    public String text() {
        return text;
    }

    /** @return whether there is neither text nor a flag */
    public boolean isEmpty() {
        return text.isEmpty() && flags.isEmpty();
    }

    /**
     * Positional text split on whitespace.
     *
     * <pre>{@code ActionArgs.parse("give diamond 3").words(); // [give, diamond, 3] }</pre>
     *
     * @return words; empty list for empty text
     */
    public List<String> words() {
        return text.isBlank() ? List.of() : Arrays.asList(text.trim().split("\\s+"));
    }

    /**
     * One positional word.
     *
     * <pre>{@code args.word(0).orElse("default"); }</pre>
     *
     * @param index 0-based index
     * @return the word
     */
    public Optional<String> word(int index) {
        List<String> words = words();
        return index >= 0 && index < words.size() ? Optional.of(words.get(index)) : Optional.empty();
    }

    /** @return all flags, canonical lower-case name → value ({@code "true"} for switches) */
    public Map<String, String> flags() {
        return flags;
    }

    /**
     * Flag-shaped tokens that were not accepted as flags and stayed in {@link #text()}.
     *
     * @return ignored tokens
     */
    public List<String> ignoredFlags() {
        return ignoredFlags;
    }

    /**
     * Whether a flag or switch is present ({@code -all}). A switch written {@code -all:false} counts as absent.
     *
     * <pre>{@code if (args.has("all")) { ... } }</pre>
     *
     * @param name flag name
     * @return presence
     */
    public boolean has(String name) {
        String v = flags.get(name.toLowerCase(Locale.ROOT));
        return v != null && !v.equalsIgnoreCase("false");
    }

    /**
     * Raw flag value.
     *
     * <pre>{@code String id = args.flag("id").orElse("default"); }</pre>
     *
     * @param name flag name
     * @return value
     */
    public Optional<String> flag(String name) {
        return Optional.ofNullable(flags.get(name.toLowerCase(Locale.ROOT)));
    }

    /**
     * Text flag with default.
     *
     * <pre>{@code String color = args.string("color", "white"); }</pre>
     *
     * @param name flag name
     * @param def  default
     * @return value or default
     */
    public String string(String name, String def) {
        return flag(name).orElse(def);
    }

    /**
     * Integer flag; default when absent or not a number.
     *
     * <pre>{@code int amount = args.integer("amount", 1); }</pre>
     *
     * @param name flag name
     * @param def  default
     * @return value or default
     */
    public int integer(String name, int def) {
        return flag(name).flatMap(ActionArgs::parseInt).orElse(def);
    }

    /**
     * Decimal flag; default when absent or not a number.
     *
     * <pre>{@code float pitch = args.decimal("pitch", 1f); }</pre>
     *
     * @param name flag name
     * @param def  default
     * @return value or default
     */
    public float decimal(String name, float def) {
        return (float) decimal(name, (double) def);
    }

    /**
     * Decimal flag; default when absent or not a number.
     *
     * <pre>{@code double amount = args.decimal("amount", 10.0); }</pre>
     *
     * @param name flag name
     * @param def  default
     * @return value or default
     */
    public double decimal(String name, double def) {
        return flag(name).flatMap(ActionArgs::parseDouble).orElse(def);
    }

    /**
     * Boolean flag: {@code true}/{@code yes}/{@code on}/{@code 1} or a bare switch.
     *
     * <pre>{@code boolean silent = args.bool("silent", false); }</pre>
     *
     * @param name flag name
     * @param def  default when absent or not a boolean
     * @return value or default
     */
    public boolean bool(String name, boolean def) {
        return flag(name).flatMap(ActionArgs::parseBoolean).orElse(def);
    }

    /**
     * Duration flag in ticks. Accepts {@code 40} (ticks), {@code 40t}, {@code 2s}, {@code 1.5s},
     * {@code 500ms}, {@code 1m}, {@code 1h}.
     *
     * <pre>{@code int stay = args.ticks("stay", 40); // "-stay:2s" -> 40 }</pre>
     *
     * @param name flag name
     * @param def  default in ticks
     * @return ticks or default
     */
    public int ticks(String name, int def) {
        return flag(name).flatMap(ActionArgs::parseTicks).orElse(def);
    }

    /**
     * Enum flag, matched case-insensitively with {@code -}/space treated as {@code _}.
     *
     * <pre>{@code BossBar.Color c = args.enumValue("color", BossBar.Color.class, BossBar.Color.WHITE); }</pre>
     *
     * @param name flag name
     * @param type enum class
     * @param def  default when absent or unknown
     * @param <E>  enum type
     * @return value or default
     */
    public <E extends Enum<E>> E enumValue(String name, Class<E> type, E def) {
        return flag(name).flatMap(v -> parseEnum(v, type)).orElse(def);
    }

    // ---- value parsing (shared with validation) --------------------------------------------

    /**
     * Parses an integer.
     *
     * @param s text
     * @return value
     */
    public static Optional<Integer> parseInt(String s) {
        try {
            return Optional.of(Integer.parseInt(s.trim()));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    /**
     * Parses a finite decimal.
     *
     * @param s text
     * @return value
     */
    public static Optional<Double> parseDouble(String s) {
        try {
            double d = Double.parseDouble(s.trim());
            return Double.isFinite(d) ? Optional.of(d) : Optional.empty();
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    /**
     * Parses {@code true/yes/on/1} and {@code false/no/off/0}.
     *
     * @param s text
     * @return value
     */
    public static Optional<Boolean> parseBoolean(String s) {
        return switch (s.trim().toLowerCase(Locale.ROOT)) {
            case "true", "yes", "on", "1" -> Optional.of(true);
            case "false", "no", "off", "0" -> Optional.of(false);
            default -> Optional.empty();
        };
    }

    /**
     * Parses a duration ({@code 40}, {@code 40t}, {@code 2s}, {@code 500ms}, {@code 1m}, {@code 1h}) to ticks.
     *
     * <pre>{@code ActionArgs.parseTicks("1.5s"); // Optional[30] }</pre>
     *
     * @param s text
     * @return ticks (rounded, never negative)
     */
    public static Optional<Integer> parseTicks(String s) {
        Matcher m = DURATION.matcher(s.trim().toLowerCase(Locale.ROOT));
        if (!m.matches()) {
            return Optional.empty();
        }
        double v = Double.parseDouble(m.group(1));
        String unit = m.group(2) == null ? "t" : m.group(2);
        double ticks = switch (unit) {
            case "ms" -> v / 50.0;
            case "s" -> v * 20.0;
            case "m" -> v * 1200.0;
            case "h" -> v * 72000.0;
            default -> v;
        };
        return ticks > Integer.MAX_VALUE ? Optional.empty() : Optional.of((int) Math.round(ticks));
    }

    /**
     * Parses an enum constant leniently.
     *
     * @param s    text
     * @param type enum class
     * @param <E>  enum type
     * @return constant
     */
    public static <E extends Enum<E>> Optional<E> parseEnum(String s, Class<E> type) {
        String norm = s.trim().replace('-', '_').replace(' ', '_');
        for (E e : type.getEnumConstants()) {
            if (e.name().equalsIgnoreCase(norm)) {
                return Optional.of(e);
            }
        }
        return Optional.empty();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ActionArgs a && a.text.equals(text) && a.flags.equals(flags);
    }

    @Override
    public int hashCode() {
        return Objects.hash(text, flags);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(text);
        flags.forEach((k, v) -> sb.append(sb.length() > 0 ? " " : "").append('-').append(k)
                .append(v.equals("true") ? "" : ":" + (v.contains(" ") ? "\"" + v + "\"" : v)));
        return sb.toString();
    }
}
