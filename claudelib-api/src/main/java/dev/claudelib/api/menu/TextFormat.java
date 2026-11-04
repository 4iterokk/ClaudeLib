package dev.claudelib.api.menu;

/**
 * How menu text (titles, names, lore, messages) is parsed.
 *
 * <pre>{@code Menu.builder(this, "main").textFormat(TextFormat.LEGACY); }</pre>
 */
public enum TextFormat {
    /** MiniMessage if the text contains a {@code <tag>}, otherwise legacy {@code &} codes. */
    AUTO,
    /** Always MiniMessage. */
    MINIMESSAGE,
    /** Always legacy {@code &} codes (and {@code &#RRGGBB}). */
    LEGACY
}
