package dev.claudelib.api.item;

import java.util.Optional;
import java.util.Set;
import org.bukkit.plugin.Plugin;

/**
 * Registry of pagination sources, namespaced as {@code <plugin>:<key>}.
 *
 * <pre>{@code
 * ClaudeLib.api().items().registerSource(this, "kits", ctx -> entries);
 * }</pre>
 *
 * Sources are unregistered automatically when the owning plugin disables.
 */
public interface ItemSourceRegistry {

    /**
     * Registers (or replaces) a source as {@code <plugin namespace>:<key>}.
     *
     * <pre>{@code registry.registerSource(this, "kits", ctx -> List.of()); }</pre>
     *
     * @param owner  owning plugin
     * @param key    key, {@code [a-z0-9_-]+}
     * @param source source
     */
    void registerSource(Plugin owner, String key, ItemSource source);

    /**
     * Unregisters a source.
     *
     * <pre>{@code registry.unregisterSource(this, "kits"); }</pre>
     *
     * @param owner owning plugin
     * @param key   key
     * @return whether it existed
     */
    boolean unregisterSource(Plugin owner, String key);

    /**
     * Finds a source.
     *
     * <pre>{@code registry.source("claudeduels:kits"); }</pre>
     *
     * @param namespacedKey {@code plugin:key}
     * @return source
     */
    Optional<ItemSource> source(String namespacedKey);

    /** @return all registered {@code plugin:key} names */
    Set<String> keys();
}
