package dev.claudelib.api.placeholder;

import java.util.Set;
import org.bukkit.plugin.Plugin;

/**
 * Registry of custom {@code {namespace:key}} placeholders. Registering {@code "elo"} from
 * {@code ClaudeDuels} handles {@code {claudeduels:elo}} and {@code {claudeduels:elo:<anything>}}.
 *
 * <pre>{@code
 * ClaudeLib.api().placeholders().register(this, "elo", (ctx, key) -> String.valueOf(stats.elo(ctx.player())));
 * }</pre>
 *
 * Providers are unregistered automatically when the owning plugin disables.
 */
public interface PlaceholderRegistry {

    /**
     * Registers (or replaces) a provider.
     *
     * <pre>{@code registry.register(this, "elo", (ctx, key) -> "1200"); }</pre>
     *
     * @param owner    owning plugin
     * @param key      key, {@code [a-z0-9_-]+}
     * @param provider provider
     */
    void register(Plugin owner, String key, PlaceholderProvider provider);

    /**
     * Unregisters a provider.
     *
     * <pre>{@code registry.unregister(this, "elo"); }</pre>
     *
     * @param owner owning plugin
     * @param key   key
     * @return whether it existed
     */
    boolean unregister(Plugin owner, String key);

    /** @return all {@code namespace:key} names */
    Set<String> keys();
}
