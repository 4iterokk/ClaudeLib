package dev.claudelib.api.requirement;

import java.util.Set;
import org.bukkit.plugin.Plugin;

/**
 * Registry of requirement types. Custom types are namespaced: registering {@code "in queue"} from
 * {@code ClaudeDuels} makes {@code type: claudeduels:in queue} (and {@code !claudeduels:in queue}) available.
 *
 * <pre>{@code
 * ClaudeLib.api().requirements().register(this, "in queue", RequirementFactory.of(
 *         cfg -> ctx -> queue.contains(ctx.player())));
 * }</pre>
 *
 * Types are unregistered automatically when the owning plugin disables.
 */
public interface RequirementRegistry {

    /**
     * Registers (or replaces) a requirement type.
     *
     * <pre>{@code registry.register(this, "in queue", cfg -> ctx -> queue.contains(ctx.player())); }</pre>
     *
     * @param owner   owning plugin
     * @param type    type name (spaces allowed, lower-case)
     * @param factory factory
     */
    default void register(Plugin owner, String type, RequirementFactory factory) {
        register(owner, type, factory, "");
    }

    /**
     * Registers with a usage string for {@code /claudelib dump-registry}.
     *
     * <pre>{@code registry.register(this, "min elo", factory, "elo: <int>"); }</pre>
     *
     * @param owner   owning plugin
     * @param type    type name
     * @param factory factory
     * @param usage   description of the keys
     */
    void register(Plugin owner, String type, RequirementFactory factory, String usage);

    /**
     * Unregisters a type.
     *
     * <pre>{@code registry.unregister(this, "in queue"); }</pre>
     *
     * @param owner owning plugin
     * @param type  type name
     * @return whether it existed
     */
    boolean unregister(Plugin owner, String type);

    /** @return all type names ({@code has permission}, {@code claudeduels:in queue}, ...) */
    Set<String> keys();
}
