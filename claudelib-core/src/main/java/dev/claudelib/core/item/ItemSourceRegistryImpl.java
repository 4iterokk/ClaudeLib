package dev.claudelib.core.item;

import dev.claudelib.api.item.ItemSource;
import dev.claudelib.api.item.ItemSourceRegistry;
import dev.claudelib.core.registry.OwnedRegistry;
import dev.claudelib.core.util.Keys;
import java.util.Optional;
import java.util.Set;
import org.bukkit.plugin.Plugin;

public final class ItemSourceRegistryImpl implements ItemSourceRegistry {

    private final OwnedRegistry<ItemSource> registry = new OwnedRegistry<>();

    @Override
    public void registerSource(Plugin owner, String key, ItemSource source) {
        registry.put(Keys.namespaced(owner, Keys.requireSimple(key)), owner, source, "");
    }

    @Override
    public boolean unregisterSource(Plugin owner, String key) {
        return registry.remove(Keys.namespaced(owner, key), owner);
    }

    @Override
    public Optional<ItemSource> source(String namespacedKey) {
        return registry.get(namespacedKey).map(OwnedRegistry.Entry::value);
    }

    @Override
    public Set<String> keys() {
        return registry.keys();
    }

    public OwnedRegistry<ItemSource> raw() {
        return registry;
    }
}
