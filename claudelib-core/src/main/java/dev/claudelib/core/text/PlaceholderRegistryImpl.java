package dev.claudelib.core.text;

import dev.claudelib.api.placeholder.PlaceholderProvider;
import dev.claudelib.api.placeholder.PlaceholderRegistry;
import dev.claudelib.core.registry.OwnedRegistry;
import dev.claudelib.core.util.Keys;
import java.util.Optional;
import java.util.Set;
import org.bukkit.plugin.Plugin;

public final class PlaceholderRegistryImpl implements PlaceholderRegistry {

    private final OwnedRegistry<PlaceholderProvider> registry = new OwnedRegistry<>();

    @Override
    public void register(Plugin owner, String key, PlaceholderProvider provider) {
        registry.put(Keys.namespaced(owner, Keys.requireSimple(key)), owner, provider, "");
    }

    @Override
    public boolean unregister(Plugin owner, String key) {
        return registry.remove(Keys.namespaced(owner, key), owner);
    }

    @Override
    public Set<String> keys() {
        return registry.keys();
    }

    public Optional<PlaceholderProvider> find(String namespacedKey) {
        return registry.get(namespacedKey).map(OwnedRegistry.Entry::value);
    }

    public OwnedRegistry<PlaceholderProvider> raw() {
        return registry;
    }
}
