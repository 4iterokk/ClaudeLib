package dev.claudelib.core.text;

import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.minimessage.tag.standard.StandardTags;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/**
 * Single-pass legacy → MiniMessage converter plus small caches.
 *
 * <p>Handles {@code &a}/{@code §a}, {@code &l}..., {@code &r}, {@code &#RRGGBB}/{@code §#RRGGBB},
 * {@code §x§R§R§G§G§B§B}/{@code &x&R&R&G&G&B&B}. MiniMessage tags already in the text are left untouched,
 * so formats can be mixed. A legacy colour ends the legacy decorations before it (vanilla semantics) but
 * never MiniMessage tags: in pure legacy runs the previous tags are closed (flat component tree); when a
 * MiniMessage tag sits in between, closing could pop the wrong tag, so decorations are negated
 * ({@code <!bold>}) instead. {@code &r} becomes {@code <reset>} in that case.
 */
public final class Colors {

    public static final MiniMessage MM = MiniMessage.miniMessage();
    public static final LegacyComponentSerializer SECTION = LegacyComponentSerializer.builder()
            .character('§').hexColors().useUnusualXRepeatedCharacterHexFormat().build();

    private static final TagResolver FORMATTING = TagResolver.resolver(StandardTags.color(), StandardTags.decorations(),
            StandardTags.gradient(), StandardTags.rainbow(), StandardTags.transition(), StandardTags.font(),
            StandardTags.reset());
    /** An escape, a complete tag with simple arguments (group 1 = name), or a lone special character. */
    private static final Pattern TAG_OR_ESCAPE = Pattern.compile(
            "\\\\[<\\\\]|</?([!#a-zA-Z0-9_]+)(?::[^<>'\"\\\\]*)?/?>|[<\\\\]");

    private static final int CACHE_LIMIT = 4096;
    private static final int MAX_CACHED_LENGTH = 1024;

    /** Index = code char; value = MiniMessage tag name, or null. */
    private static final String[] TAGS = new String[128];
    /** Index = code char; true for decorations. */
    private static final boolean[] DECORATION = new boolean[128];

    static {
        String[] colors = {"black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple", "gold",
                "gray", "dark_gray", "blue", "green", "aqua", "red", "light_purple", "yellow", "white"};
        String codes = "0123456789abcdef";
        for (int i = 0; i < 16; i++) {
            TAGS[codes.charAt(i)] = colors[i];
            TAGS[Character.toUpperCase(codes.charAt(i))] = colors[i];
        }
        String[][] decorations = {{"k", "obfuscated"}, {"l", "bold"}, {"m", "strikethrough"},
                {"n", "underlined"}, {"o", "italic"}};
        for (String[] d : decorations) {
            char c = d[0].charAt(0);
            TAGS[c] = d[1];
            TAGS[Character.toUpperCase(c)] = d[1];
            DECORATION[c] = true;
            DECORATION[Character.toUpperCase(c)] = true;
        }
    }

    private static final Cache<String> CONVERTED = new Cache<>();
    private static final Cache<Component> PARSED = new Cache<>();

    private Colors() {
    }

    // ---- conversion ------------------------------------------------------------------------

    /** Whether {@code text} may contain a legacy code (cheap pre-check). */
    public static boolean hasLegacy(String text) {
        return text.indexOf('&') >= 0 || text.indexOf('§') >= 0;
    }

    /** Converts legacy/hex codes to MiniMessage; MiniMessage tags are kept. Cached. */
    public static String toMiniMessage(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        if (!hasLegacy(text)) {
            return text;
        }
        return CONVERTED.get(text, Colors::convert);
    }

    /** Legacy-only text: {@code <} is literal, legacy/hex codes are converted. */
    public static String legacyToMiniMessage(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        return toMiniMessage(escape(text));
    }

    /**
     * Makes {@code text} literal in MiniMessage. Unlike {@code MiniMessage#escapeTags} it also escapes incomplete
     * tags and backslashes: two harmless values next to each other could otherwise form one live tag.
     */
    public static String escape(String text) {
        return text.indexOf('<') < 0 && text.indexOf('\\') < 0 ? text
                : text.replace("\\", "\\\\").replace("<", "\\<");
    }

    /**
     * Keeps colour, decoration and font tags of MiniMessage source and makes all other tags (click, hover,
     * insertion...) literal. Existing escapes ({@code \<}) stay as they are.
     */
    public static String formattingOnly(String source) {
        if (source.indexOf('<') < 0 && source.indexOf('\\') < 0) {
            return source;
        }
        return TAG_OR_ESCAPE.matcher(source).replaceAll(r -> {
            String s = r.group();
            boolean keep = r.group(1) != null ? FORMATTING.has(r.group(1).toLowerCase(Locale.ROOT)) : s.length() > 1;
            return Matcher.quoteReplacement(keep ? s : "\\" + s);
        });
    }

    /** Uncached single-pass conversion. */
    static String convert(String in) {
        int len = in.length();
        StringBuilder out = new StringBuilder(len + 32);
        // Legacy tags currently open, innermost last (one colour + at most 5 decorations).
        String[] open = new String[8];
        int depth = 0;
        // No '<' seen since the open legacy tags were emitted, so closing them is safe.
        boolean clean = true;
        int i = 0;
        while (i < len) {
            char c = in.charAt(i);
            if (c == '<') {
                clean = depth == 0;
            }
            if ((c != '&' && c != '§') || i + 1 >= len) {
                out.append(c);
                i++;
                continue;
            }
            char n = in.charAt(i + 1);
            String hex = null;
            int consumed = 0;
            if (n == '#' && isHex(in, i + 2, 6, 1)) {
                hex = in.substring(i + 2, i + 8);
                consumed = 8;
            } else if ((n == 'x' || n == 'X') && isHex(in, i + 3, 6, 2) && isCodeChars(in, i + 2)) {
                char[] h = new char[6];
                for (int k = 0; k < 6; k++) {
                    h[k] = in.charAt(i + 3 + k * 2);
                }
                hex = new String(h);
                consumed = 14;
            }
            if (hex != null) {
                depth = endAll(out, open, depth, clean);
                clean = true;
                String tag = "#" + hex.toLowerCase(java.util.Locale.ROOT);
                out.append('<').append(tag).append('>');
                open[depth++] = tag;
                i += consumed;
                continue;
            }
            if (n == 'r' || n == 'R') {
                if (clean) {
                    depth = closeAll(out, open, depth);
                } else {
                    out.append("<reset>");
                    depth = 0;
                    clean = true;
                }
                i += 2;
                continue;
            }
            String tag = n < 128 ? TAGS[n] : null;
            if (tag == null) {
                out.append(c);
                i++;
                continue;
            }
            if (DECORATION[n]) {
                if (!contains(open, depth, tag) && depth < open.length) {
                    out.append('<').append(tag).append('>');
                    open[depth++] = tag;
                }
            } else {
                depth = endAll(out, open, depth, clean);
                clean = true;
                out.append('<').append(tag).append('>');
                open[depth++] = tag;
            }
            i += 2;
        }
        return out.toString();
    }

    /** Ends the open legacy tags before a new colour: closes them if safe, else negates decorations. */
    private static int endAll(StringBuilder out, String[] open, int depth, boolean clean) {
        if (clean) {
            return closeAll(out, open, depth);
        }
        for (int d = 0; d < depth; d++) {
            if (open[d].charAt(0) != '#' && isDecorationName(open[d])) {
                out.append("<!").append(open[d]).append('>');
            }
            open[d] = null;
        }
        return 0;
    }

    private static boolean isDecorationName(String tag) {
        return switch (tag) {
            case "obfuscated", "bold", "strikethrough", "underlined", "italic" -> true;
            default -> false;
        };
    }

    private static int closeAll(StringBuilder out, String[] open, int depth) {
        for (int d = depth - 1; d >= 0; d--) {
            out.append("</").append(open[d]).append('>');
            open[d] = null;
        }
        return 0;
    }

    private static boolean contains(String[] open, int depth, String tag) {
        for (int d = 0; d < depth; d++) {
            if (open[d].equals(tag)) {
                return true;
            }
        }
        return false;
    }

    /** {@code count} hex digits starting at {@code from}, every {@code step} chars. */
    private static boolean isHex(String s, int from, int count, int step) {
        int last = from + (count - 1) * step;
        if (last >= s.length()) {
            return false;
        }
        for (int k = 0; k < count; k++) {
            char c = s.charAt(from + k * step);
            if (Character.digit(c, 16) < 0) {
                return false;
            }
        }
        return true;
    }

    /** For {@code §x§R§R...}: chars at from, from+2, ... (6 of them) are {@code &} or {@code §}. */
    private static boolean isCodeChars(String s, int from) {
        for (int k = 0; k < 6; k++) {
            char c = s.charAt(from + k * 2);
            if (c != '&' && c != '§') {
                return false;
            }
        }
        return true;
    }

    // ---- parsing ---------------------------------------------------------------------------

    /** Deserializes MiniMessage source, cached (components are immutable). */
    public static Component parseMiniMessage(String source) {
        if (source.isEmpty()) {
            return Component.empty();
        }
        return PARSED.get(source, MM::deserialize);
    }

    /** Removes all MiniMessage tags and legacy codes. */
    public static String strip(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        return MM.stripTags(toMiniMessage(text));
    }

    /** Drops cached entries (e.g. on reload). */
    public static void clearCaches() {
        CONVERTED.map.clear();
        PARSED.map.clear();
    }

    /** Lock-free bounded cache; cleared wholesale when full (cheap, and hot entries refill instantly). */
    private static final class Cache<V> {
        private final ConcurrentHashMap<String, V> map = new ConcurrentHashMap<>();

        V get(String key, Function<String, V> compute) {
            if (key.length() > MAX_CACHED_LENGTH) {
                return compute.apply(key);
            }
            V v = map.get(key);
            if (v != null) {
                return v;
            }
            v = compute.apply(key);
            if (map.size() >= CACHE_LIMIT) {
                map.clear();
            }
            map.put(key, v);
            return v;
        }
    }
}
