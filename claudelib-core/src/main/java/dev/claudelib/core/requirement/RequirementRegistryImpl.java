package dev.claudelib.core.requirement;

import dev.claudelib.api.requirement.Requirement;
import dev.claudelib.api.requirement.RequirementConfig;
import dev.claudelib.api.requirement.RequirementConfigException;
import dev.claudelib.api.requirement.RequirementFactory;
import dev.claudelib.api.requirement.RequirementRegistry;
import dev.claudelib.core.Core;
import dev.claudelib.core.registry.OwnedRegistry;
import dev.claudelib.core.util.Keys;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.plugin.Plugin;

public final class RequirementRegistryImpl implements RequirementRegistry {

    /** Thrown when a type is unknown. */
    public static final class UnknownTypeException extends Exception {
        private static final long serialVersionUID = 1L;
        private final String hint;

        UnknownTypeException(String message, String hint) {
            super(message);
            this.hint = hint;
        }

        public Optional<String> hint() {
            return Optional.ofNullable(hint);
        }
    }

    private final Core core;
    private final OwnedRegistry<RequirementFactory> registry = new OwnedRegistry<>();
    private final Set<String> warned = ConcurrentHashMap.newKeySet();

    public RequirementRegistryImpl(Core core) {
        this.core = core;
    }

    @Override
    public void register(Plugin owner, String type, RequirementFactory factory, String usage) {
        String t = Keys.normalize(type);
        if (t.isEmpty() || t.startsWith("!") || t.contains(":")) {
            throw new IllegalArgumentException("Invalid requirement type '" + type + "'");
        }
        registry.put(Keys.namespaced(owner, t), owner, factory, usage);
    }

    public void registerBuiltin(String type, RequirementFactory factory, String usage) {
        registry.put(type, core.plugin(), factory, usage);
    }

    @Override
    public boolean unregister(Plugin owner, String type) {
        return registry.remove(Keys.namespaced(owner, Keys.normalize(type)), owner);
    }

    @Override
    public Set<String> keys() {
        return registry.keys();
    }

    public OwnedRegistry<RequirementFactory> raw() {
        return registry;
    }

    /**
     * Creates a requirement. {@code !type} inverts any type. Unknown namespaced types become lazy
     * requirements (resolved on first test) so plugin load order does not matter.
     *
     * @return requirement and whether the type was known
     */
    public Created create(String rawType, RequirementConfig config) throws UnknownTypeException {
        String type = Keys.normalize(rawType);
        Optional<RequirementFactory> exact = factory(type);
        if (exact.isPresent()) {
            return new Created(exact.get().create(config), true);
        }
        if (type.startsWith("!") && type.length() > 1) {
            String inner = type.substring(1).trim();
            Optional<RequirementFactory> f = factory(inner);
            if (f.isPresent()) {
                return new Created(f.get().create(new RequirementConfig(inner, config.values())).negate(), true);
            }
            if (inner.contains(":")) {
                return new Created(new LazyRequirement(inner, config).negate(), false);
            }
        }
        if (type.contains(":")) {
            return new Created(new LazyRequirement(type, config), false);
        }
        throw new UnknownTypeException("Unknown requirement type '" + rawType + "'",
                Keys.didYouMean(type.startsWith("!") ? type.substring(1) : type, keys())
                        .orElse("see /claudelib dump-registry for all types"));
    }

    /**
     * @param requirement requirement
     * @param known       whether the type was registered at parse time
     */
    public record Created(Requirement requirement, boolean known) {
    }

    private Optional<RequirementFactory> factory(String type) {
        return registry.get(type).map(OwnedRegistry.Entry::value);
    }

    private final class LazyRequirement implements Requirement {
        private final String type;
        private final RequirementConfig config;
        private volatile Requirement delegate;

        LazyRequirement(String type, RequirementConfig config) {
            this.type = type;
            this.config = config;
        }

        @Override
        public boolean test(dev.claudelib.api.requirement.RequirementContext ctx) {
            Requirement d = delegate;
            if (d == null) {
                Optional<RequirementFactory> f = factory(type);
                if (f.isEmpty()) {
                    if (warned.add(type)) {
                        core.plugin().getLogger().warning("Requirement type '" + type
                                + "' is not registered; treating it as failed");
                    }
                    return false;
                }
                try {
                    d = f.get().create(config);
                } catch (RequirementConfigException e) {
                    if (warned.add(type + ":cfg")) {
                        core.plugin().getLogger().warning("Requirement '" + type + "': " + e.getMessage());
                    }
                    return false;
                }
                delegate = d;
            }
            return d.test(ctx);
        }
    }
}
