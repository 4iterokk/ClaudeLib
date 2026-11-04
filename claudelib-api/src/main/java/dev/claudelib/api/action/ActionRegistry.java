package dev.claudelib.api.action;

import java.util.Set;
import org.bukkit.plugin.Plugin;

/**
 * Registry of action types. Custom types are namespaced: registering {@code "queue"} from plugin
 * {@code ClaudeDuels} makes {@code [claudeduels:queue] <args>} available in YAML.
 *
 * <pre>{@code
 * ClaudeLib.api().actions().register(this, "queue", ctx -> queue.join(ctx.player(), ctx.argument()));
 * }</pre>
 *
 * Actions are unregistered automatically when the owning plugin disables.
 */
public interface ActionRegistry {

    /**
     * Registers (or replaces) an action type.
     *
     * <pre>{@code registry.register(this, "heal", ctx -> ctx.player().setHealth(20)); }</pre>
     *
     * @param owner  owning plugin
     * @param key    key, {@code [a-z0-9_-]+}
     * @param action handler; {@link ActionContext#argument()} holds the line's arguments
     */
    default void register(Plugin owner, String key, ClickAction action) {
        register(owner, key, action, "");
    }

    /**
     * Registers (or replaces) an action type with a usage string shown by {@code /claudelib dump-registry}.
     *
     * <pre>{@code registry.register(this, "queue", handler, "[claudeduels:queue] <mode>"); }</pre>
     *
     * @param owner  owning plugin
     * @param key    key
     * @param action handler
     * @param usage  usage description
     */
    void register(Plugin owner, String key, ClickAction action, String usage);

    /**
     * Unregisters an action type.
     *
     * <pre>{@code registry.unregister(this, "queue"); }</pre>
     *
     * @param owner owning plugin
     * @param key   key
     * @return whether it existed
     */
    boolean unregister(Plugin owner, String key);

    /** @return all action keys ({@code message}, {@code claudeduels:queue}, ...) */
    Set<String> keys();
}
