package dev.claudelib.api.placeholder;

import java.util.Objects;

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

    /**
     * Whether values are trusted text that may carry formatting (MiniMessage tags or legacy {@code &}
     * codes), e.g. a kit display name from the plugin's config. Trusted values are not escaped; legacy
     * codes are converted to MiniMessage. Never mark a provider trusted that returns player-controlled
     * text (chat input, player names, sign text). Values are still sanitized inside command actions.
     *
     * <pre>{@code
     * api.placeholders().register(this, "kit", PlaceholderProvider.trusted((ctx, key) -> kit.displayName()));
     * }</pre>
     *
     * @return {@code false} by default
     */
    default boolean trusted() {
        return false;
    }

    /**
     * Wraps a provider so its values are {@link #trusted() trusted} formatted text.
     *
     * <pre>{@code PlaceholderProvider name = PlaceholderProvider.trusted((ctx, key) -> "<gold>VIP"); }</pre>
     *
     * @param provider provider returning plugin-controlled, possibly formatted text
     * @return trusted provider
     */
    static PlaceholderProvider trusted(PlaceholderProvider provider) {
        Objects.requireNonNull(provider, "provider");
        return new PlaceholderProvider() {
            @Override
            public String resolve(PlaceholderContext ctx, String key) {
                return provider.resolve(ctx, key);
            }

            @Override
            public boolean trusted() {
                return true;
            }
        };
    }
}
