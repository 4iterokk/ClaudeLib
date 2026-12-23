package dev.claudelib.core.text;

import dev.claudelib.api.menu.MenuSession;
import dev.claudelib.api.menu.TextFormat;
import dev.claudelib.api.menu.ViewContext;
import dev.claudelib.core.Ctx;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;

/**
 * Text pipeline: built-in placeholders → custom providers → PlaceholderAPI → MiniMessage/legacy parsing.
 * Player-controlled values are escaped for the target (MiniMessage tags, or command separators).
 */
public final class TextPipeline {

    /** How substituted values are escaped. */
    public enum Escape {
        /** Raw values. */
        NONE,
        /** Values are escaped so they cannot inject MiniMessage tags. */
        MINIMESSAGE,
        /** Values lose newlines, {@code ;} and a leading {@code /} (for commands). */
        COMMAND,
        /**
         * {@link #COMMAND} for commands with elevated permissions: a value must also be exactly one word and
         * not a target selector, unless written as {@code {name...}}. Violations throw {@link UnsafeValueException}.
         */
        COMMAND_LINE
    }

    private static final String BRACES = "\\{([a-z0-9_.-]+(?::[^{}\\s]+)?)}";
    private static final Pattern PLACEHOLDER = Pattern.compile(BRACES);
    /** A built-in/custom placeholder (group 1 = name) or a possible PlaceholderAPI one. */
    private static final Pattern TOKEN = Pattern.compile(BRACES + "|%[^%\\s]+%");
    /** Characters that would end, start or break a PlaceholderAPI placeholder. */
    private static final Pattern UNSAFE_IN_PAPI = Pattern.compile("[%{}\\s]");
    /** "Everyone" in many commands ({@code eco give * 10}). */
    private static final Pattern ALL_PLAYERS = Pattern.compile("\\*+");
    /** {@code {arg:message...}}: the author accepts several words in a command. */
    private static final String ALL_WORDS = "...";

    public static final MiniMessage MM = Colors.MM;

    private final PlaceholderRegistryImpl providers;
    private final PapiBridge papi;

    public TextPipeline(PlaceholderRegistryImpl providers, PapiBridge papi) {
        this.providers = providers;
        this.papi = papi;
    }

    // ---- resolution ------------------------------------------------------------------------

    /**
     * Resolves all placeholders in one pass over the template. Substituted values are never scanned
     * again, so a player-supplied value such as {@code %other_placeholder%} stays plain text.
     *
     * @throws UnsafeValueException only for {@link Escape#COMMAND_LINE}
     */
    public String resolve(String text, ViewContext ctx, Escape escape) {
        if (text == null || text.isEmpty()) {
            return text == null ? "" : text;
        }
        return substitute(text, ctx.player(), escape, name -> lookup(name, ctx));
    }

    /** Resolves only PlaceholderAPI placeholders (no-op without PAPI). */
    public String resolvePapi(String text, Player player, Escape escape) {
        return substitute(text, player, escape, name -> null);
    }

    /** Resolves the viewer's name placeholders and PlaceholderAPI (holograms); {@code viewer} may be null. */
    public String resolveViewer(String text, Player viewer, Escape escape) {
        return substitute(text, viewer, escape, name -> viewer == null ? null : viewerValue(name, viewer));
    }

    private String substitute(String text, Player player, Escape escape, Function<String, Value> lookup) {
        if (text.indexOf('{') < 0 && text.indexOf('%') < 0) {
            return text;
        }
        boolean usePapi = text.indexOf('%') >= 0 && papi.available();
        Matcher m = TOKEN.matcher(text);
        StringBuilder sb = new StringBuilder();
        int pos = 0;
        while (m.find(pos)) {
            sb.append(text, pos, m.start());
            String token = m.group();
            pos = m.end();
            if (m.group(1) != null) {
                boolean allWords = m.group(1).endsWith(ALL_WORDS);
                Value v = lookup.apply(baseName(m.group(1)));
                sb.append(v == null ? token : escapeValue(token, v.text(), escape, v.trust(), allWords));
                continue;
            }
            String value = usePapi ? papiValue(token, player, lookup) : null;
            if (value == null) {
                // Not a PAPI placeholder: a literal '%', go on right after it.
                sb.append('%');
                pos = m.start() + 1;
            } else if (escape == Escape.MINIMESSAGE) {
                // PAPI values often carry legacy colours: keep them, but '<' stays literal.
                sb.append(Colors.legacyToMiniMessage(value));
            } else {
                sb.append(escapeValue(token, value, escape, Trust.NONE, false));
            }
        }
        return sb.append(text, pos, text.length()).toString();
    }

    /**
     * Value of a {@code %expansion_params%} token, or null if it is not one. Params may contain built-in
     * placeholders ({@code %some_{arg:x}%}), but the expansion itself must be written in the template and
     * the inserted values cannot start another placeholder.
     */
    private String papiValue(String token, Player player, Function<String, Value> lookup) {
        String query = token;
        int brace = token.indexOf('{');
        if (brace >= 0) {
            StringBuilder sb = new StringBuilder();
            Matcher m = PLACEHOLDER.matcher(token);
            int pos = 0;
            while (m.find()) {
                Value v = lookup.apply(baseName(m.group(1)));
                if (v == null) {
                    continue;
                }
                if (token.lastIndexOf('_', brace) < 0 || UNSAFE_IN_PAPI.matcher(v.text()).find()) {
                    return null;
                }
                sb.append(token, pos, m.start()).append(v.text());
                pos = m.end();
            }
            query = sb.append(token, pos, token.length()).toString();
        }
        String value = papi.apply(player, query);
        return value == null || value.equals(query) ? null : value;
    }

    private static String baseName(String name) {
        return name.endsWith(ALL_WORDS) ? name.substring(0, name.length() - ALL_WORDS.length()) : name;
    }

    /** How far a value may format text: not at all, colours and decorations only, or with any tag. */
    private enum Trust { NONE, FORMATTING, FULL }

    private record Value(String text, Trust trust) {
        Value(String text, boolean trusted) {
            this(text, trusted ? Trust.FULL : Trust.NONE);
        }
    }

    /** Built-in placeholder names (for docs / registry dump). */
    public static final List<String> BUILTINS = List.of("player", "player_uuid", "player_displayname", "player_world",
            "menu_id", "page", "max_page", "arg:<name>", "state:<key>", "ctx:<key>", "item:<field>");

    private static Value viewerValue(String name, Player p) {
        return switch (name) {
            case "player" -> new Value(p.getName(), false);
            case "player_uuid" -> new Value(p.getUniqueId().toString(), true);
            case "player_displayname" -> new Value(MM.serialize(p.displayName()), true);
            default -> null;
        };
    }

    private Value lookup(String name, ViewContext ctx) {
        Player p = ctx.player();
        Value viewer = viewerValue(name, p);
        if (viewer != null) {
            return viewer;
        }
        Optional<MenuSession> session = ctx.findSession();
        switch (name) {
            case "player_world":
                return new Value(p.getWorld().getName(), true);
            case "menu_id":
                return new Value(ctx.menu().id().toString(), true);
            case "page":
                return new Value(String.valueOf(session.map(MenuSession::page).orElse(1)), true);
            case "max_page":
                return new Value(String.valueOf(session.map(MenuSession::maxPage).orElse(1)), true);
            default:
                break;
        }
        int colon = name.indexOf(':');
        if (colon < 0) {
            return null;
        }
        String ns = name.substring(0, colon);
        String rest = name.substring(colon + 1);
        return switch (ns) {
            case "arg" -> ctx.context().arg(rest).map(v -> new Value(v, false)).orElse(new Value("", true));
            case "state" -> new Value(session.flatMap(s -> s.state(rest)).orElse(""), false);
            case "ctx" -> ctx.context().raw(rest).map(v -> new Value(String.valueOf(v), false)).orElse(null);
            case "item" -> ctx.entry().flatMap(e -> e.field(rest)).map(v -> new Value(trustedText(v), Trust.FORMATTING)).orElse(null);
            default -> custom(ns, rest, ctx);
        };
    }

    private Value custom(String ns, String rest, ViewContext ctx) {
        if (!(ctx instanceof Ctx c)) {
            return null;
        }
        String first = rest.contains(":") ? rest.substring(0, rest.indexOf(':')) : rest;
        return providers.find(ns + ":" + first).map(p -> {
            try {
                String v = p.resolve(c, rest);
                if (v == null) {
                    return null;
                }
                return p.trusted() ? new Value(trustedText(v), true) : new Value(v, false);
            } catch (RuntimeException e) {
                c.core().plugin().getLogger().warning("Placeholder {" + ns + ":" + rest + "} failed: " + e);
                return null;
            }
        }).orElse(null);
    }

    /** Trusted formatted text as MiniMessage source: MiniMessage is kept, legacy/hex codes are converted. */
    static String trustedText(String value) {
        return Colors.toMiniMessage(value);
    }

    private static String escapeValue(String token, String value, Escape escape, Trust trust, boolean allWords) {
        return switch (escape) {
            case NONE -> value;
            case MINIMESSAGE -> switch (trust) {
                case NONE -> Colors.escape(value);
                case FORMATTING -> Colors.formattingOnly(value);
                case FULL -> value;
            };
            case COMMAND -> sanitizeCommand(value);
            case COMMAND_LINE -> allWords ? sanitizeCommand(value) : singleWord(token, sanitizeCommand(value));
        };
    }

    private static String singleWord(String token, String value) {
        if (value.isEmpty() || value.startsWith("@") || ALL_PLAYERS.matcher(value).matches()
                || value.chars().anyMatch(ch -> Character.isWhitespace(ch) || Character.isSpaceChar(ch))) {
            throw new UnsafeValueException("the value of " + token + " is empty, has several words or is a selector");
        }
        return value;
    }

    /** Strips newlines and {@code ;}, and a leading {@code /}, so a value cannot add or chain commands. */
    public static String sanitizeCommand(String value) {
        String v = value.replace("\r", "").replace("\n", "").replace(";", "");
        while (v.startsWith("/")) {
            v = v.substring(1);
        }
        return v;
    }

    // ---- parsing ---------------------------------------------------------------------------

    /**
     * Converts a template to MiniMessage source before resolution: {@code AUTO} converts legacy/hex codes and
     * keeps MiniMessage (mixed), {@code MINIMESSAGE} keeps the text, {@code LEGACY} makes {@code <} literal.
     */
    public static String toSource(String template, TextFormat format) {
        return switch (format) {
            case MINIMESSAGE -> template;
            case LEGACY -> Colors.legacyToMiniMessage(template);
            case AUTO -> Colors.toMiniMessage(template);
        };
    }

    /** Full pipeline for chat/actionbar/title text. */
    public Component parse(String template, ViewContext ctx, TextFormat format) {
        String source = toSource(template, format);
        return Colors.parseMiniMessage(resolve(source, ctx, Escape.MINIMESSAGE));
    }

    /** Item name/lore line: italics disabled unless explicitly set. */
    public Component parseItemLine(String template, ViewContext ctx, TextFormat format) {
        return parse(template, ctx, format).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    /** Lore: every line may expand into several lines when a placeholder resolves to multi-line text. */
    public List<Component> parseLore(List<String> lines, ViewContext ctx, TextFormat format) {
        List<Component> out = new ArrayList<>(lines.size());
        for (String line : lines) {
            String resolved = resolve(toSource(line, format), ctx, Escape.MINIMESSAGE);
            for (String part : resolved.split("\n", -1)) {
                out.add(Colors.parseMiniMessage(part).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            }
        }
        return out;
    }

    /** Static parse without placeholders (messages.yml, console output). */
    public static Component parseStatic(String text, UnaryOperator<String> replacer) {
        return Colors.parseMiniMessage(Colors.toMiniMessage(replacer.apply(text)));
    }

    public static String plain(Component c) {
        return PlainTextComponentSerializer.plainText().serialize(c);
    }
}
