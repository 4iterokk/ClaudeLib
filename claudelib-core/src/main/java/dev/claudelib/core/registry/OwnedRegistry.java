package dev.claudelib.core.registry;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.plugin.Plugin;

/**
 * Thread-safe key → value registry where every entry has an owning plugin.
 *
 * @param <T> value type
 */
public final class OwnedRegistry<T> {

    /**
     * Registered value.
     *
     * @param key   full key
     * @param owner owning plugin
     * @param value value
     * @param usage usage description
     * @param <T>   value type
     */
    public record Entry<T>(String key, Plugin owner, T value, String usage) {
    }

    private final Map<String, Entry<T>> entries = new ConcurrentHashMap<>();

    public void put(String key, Plugin owner, T value, String usage) {
        entries.put(key, new Entry<>(key, owner, value, usage == null ? "" : usage));
    }

    public Optional<Entry<T>> get(String key) {
        return Optional.ofNullable(entries.get(key));
    }

    public boolean remove(String key, Plugin owner) {
        Entry<T> e = entries.get(key);
        if (e != null && e.owner().equals(owner)) {
            entries.remove(key);
            return true;
        }
        return false;
    }

    public void removeAll(Plugin owner) {
        entries.values().removeIf(e -> e.owner().equals(owner));
    }

    public Set<String> keys() {
        return Collections.unmodifiableSet(new TreeSet<>(entries.keySet()));
    }

    public Collection<Entry<T>> entries() {
        return entries.values();
    }
}
