package dev.claudelib.core.text;

import dev.claudelib.api.menu.MenuSession;
import dev.claudelib.api.menu.TextFormat;
import dev.claudelib.api.menu.ViewContext;
import dev.claudelib.core.Ctx;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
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
        COMMAND
    }

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([a-z0-9_.-]+(?::[^{}\\s]+)?)}");
    private static final Pattern PAPI = Pattern.compile("%[^%\\s]+%");
    private static final Pattern MM_TAG = Pattern.compile("<[a-zA-Z#/!?][^<>]*>");
    private static final Pattern LEGACY_CODE = Pattern.compile("[&§]([0-9a-fk-orA-FK-OR]|#[0-9a-fA-F]{6})");

    public static final MiniMessage MM = MiniMessage.miniMessage();
    public static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
            .character('&').hexColors().build();

    private final PlaceholderRegistryImpl providers;
    private final PapiBridge papi;

    public TextPipeline(PlaceholderRegistryImpl providers, PapiBridge papi) {
        this.providers = providers;
        this.papi = papi;
    }

    // ---- resolution ------------------------------------------------------------------------

    /** Resolves all placeholders. */
    public String resolve(String text, ViewContext ctx, Escape escape) {
        if (text == null || text.isEmpty()) {
            return text == null ? "" : text;
        }
        String out = text;
        if (out.indexOf('{') >= 0) {
            out = replaceBuiltinsAndCustom(out, ctx, escape);
        }
        if (out.indexOf('%') >= 0 && papi.available()) {
            out = replacePapi(out, ctx.player(), escape);
        }
        return out;
    }

    private String replaceBuiltinsAndCustom(String text, ViewContext ctx, Escape escape) {
        Matcher m = PLACEHOLDER.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            Value v = lookup(m.group(1), ctx);
            String rep;
            if (v == null) {
                rep = m.group();
            } else {
                rep = escapeValue(v.text(), escape, v.trusted());
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(rep));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private String replacePapi(String text, Player player, Escape escape) {
        Matcher m = PAPI.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String raw = m.group();
            String value = papi.apply(player, raw);
            String rep;
            if (value == null || value.equals(raw)) {
                rep = raw;
            } else if (escape == Escape.MINIMESSAGE) {
                // PAPI values often carry legacy colours; convert them, which also escapes '<'.
                rep = LEGACY_CODE.matcher(value).find()
                        ? MM.serialize(LEGACY.deserialize(value.replace('§', '&')))
                        : MM.escapeTags(value);
            } else {
                rep = escapeValue(value, escape, false);
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(rep));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private record Value(String text, boolean trusted) {
    }

    /** Built-in placeholder names (for docs / registry dump). */
    public static final List<String> BUILTINS = List.of("player", "player_uuid", "player_displayname", "player_world",
            "menu_id", "page", "max_page", "arg:<name>", "state:<key>", "ctx:<key>", "item:<field>");

    private Value lookup(String name, ViewContext ctx) {
        Player p = ctx.player();
        Optional<MenuSession> session = ctx.findSession();
        switch (name) {
            case "player":
                return new Value(p.getName(), false);
            case "player_uuid":
                return new Value(p.getUniqueId().toString(), true);
            case "player_displayname":
                return new Value(MM.serialize(p.displayName()), true);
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
            case "item" -> ctx.entry().flatMap(e -> e.field(rest)).map(v -> new Value(trustedText(v), true)).orElse(null);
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

    /**
     * Trusted formatted text as MiniMessage source: text with MiniMessage tags is kept, text with only
     * legacy {@code &}/{@code §} codes is converted, plain text is kept.
     */
    static String trustedText(String value) {
        if (MM_TAG.matcher(value).find() || !LEGACY_CODE.matcher(value).find()) {
            return value;
        }
        return MM.serialize(LEGACY.deserialize(value.replace('§', '&')));
    }

    private static String escapeValue(String value, Escape escape, boolean trusted) {
        return switch (escape) {
            case NONE -> value;
            case MINIMESSAGE -> trusted ? value : MM.escapeTags(value);
            case COMMAND -> sanitizeCommand(value);
        };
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

    /** Whether text should be parsed as MiniMessage under {@code format}. */
    public static boolean isMiniMessage(String text, TextFormat format) {
        return switch (format) {
            case MINIMESSAGE -> true;
            case LEGACY -> false;
            case AUTO -> MM_TAG.matcher(text).find();
        };
    }

    /** Converts the template to MiniMessage source (legacy → MiniMessage) before resolution. */
    private static String toMiniMessageSource(String template, TextFormat format) {
        if (isMiniMessage(template, format)) {
            return template;
        }
        return MM.serialize(LEGACY.deserialize(template.replace('§', '&')));
    }

    /** Full pipeline for chat/actionbar/title text. */
    public Component parse(String template, ViewContext ctx, TextFormat format) {
        String source = toMiniMessageSource(template, format);
        return MM.deserialize(resolve(source, ctx, Escape.MINIMESSAGE));
    }

    /** Item name/lore line: italics disabled unless explicitly set. */
    public Component parseItemLine(String template, ViewContext ctx, TextFormat format) {
        return parse(template, ctx, format).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    /** Lore: every line may expand into several lines when a placeholder resolves to multi-line text. */
    public List<Component> parseLore(List<String> lines, ViewContext ctx, TextFormat format) {
        List<Component> out = new ArrayList<>(lines.size());
        for (String line : lines) {
            String resolved = resolve(toMiniMessageSource(line, format), ctx, Escape.MINIMESSAGE);
            for (String part : resolved.split("\n", -1)) {
                out.add(MM.deserialize(part).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            }
        }
        return out;
    }

    /** Static parse without placeholders (messages.yml, console output). */
    public static Component parseStatic(String text, UnaryOperator<String> replacer) {
        return MM.deserialize(replacer.apply(text));
    }

    public static String plain(Component c) {
        return PlainTextComponentSerializer.plainText().serialize(c);
    }
}
