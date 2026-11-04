package dev.claudelib.api.placeholder;

/**
 * Resolves {@code {namespace:key}} placeholders.
 *
 * <pre>{@code
 * api.placeholders().register(this, "elo", (ctx, key) -> String.valueOf(stats.elo(ctx.player())));
 * // YAML: "{claudeduels:elo}"
 * }</pre>
 */
@FunctionalInterface
public interface PlaceholderProvider {

    /**
     * Resolves a placeholder (main thread). Values are escaped before MiniMessage parsing.
     *
     * @param ctx viewer context
     * @param key everything after the namespace, e.g. {@code elo} for {@code {claudeduels:elo}}
     *            or {@code elo:ranked} for {@code {claudeduels:elo:ranked}}
     * @return value, or {@code null} to leave the placeholder untouched
     */
    String resolve(PlaceholderContext ctx, String key);
}
