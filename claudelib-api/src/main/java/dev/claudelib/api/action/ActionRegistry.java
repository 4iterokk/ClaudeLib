package dev.claudelib.api.action;

import dev.claudelib.api.menu.MenuContext;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Registry of action types, and the entry point for running action lines from your own plugin.
 * Custom types are namespaced: registering {@code "queue"} from plugin {@code ClaudeDuels} makes
 * {@code [claudeduels:queue] <args>} available in YAML.
 *
 * <pre>{@code
 * ActionRegistry actions = ClaudeLib.api().actions();
 *
 * // simple
 * actions.register(this, "queue", ctx -> queue.join(ctx.player(), ctx.argument()));
 *
 * // with flags: "[claudeduels:queue] ranked -party"
 * actions.register(this, ActionType.builder("queue")
 *         .flag(ActionFlag.toggle("party", "Queue the whole party"))
 *         .handler(ctx -> queue.join(ctx.player(), ctx.args().text(), ctx.args().has("party")))
 *         .build());
 *
 * // run anywhere, no menu needed
 * actions.run(this, player, "[sound] entity.player.levelup -p:2", "[actionbar] <green>Queued!");
 * }</pre>
 *
 * Actions are unregistered automatically when the owning plugin disables.
 */
public interface ActionRegistry {

    /**
     * Registers (or replaces) a simple action type without flags.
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
     * Registers (or replaces) a simple action type with a usage string shown by {@code /claudelib dump-registry}.
     *
     * <pre>{@code registry.register(this, "queue", handler, "[claudeduels:queue] <mode>"); }</pre>
     *
     * @param owner  owning plugin
     * @param key    key
     * @param action handler
     * @param usage  usage description
     */
    default void register(Plugin owner, String key, ClickAction action, String usage) {
        register(owner, ActionType.simple(key, action, usage));
    }

    /**
     * Registers (or replaces) a fully described action type with flags.
     *
     * <pre>{@code
     * registry.register(this, ActionType.builder("heal")
     *         .flag(ActionFlag.decimal("amount", "HP to heal", "a"))
     *         .handler(ctx -> heal(ctx.player(), ctx.args().decimal("amount", 20.0)))
     *         .build());
     * }</pre>
     *
     * @param owner owning plugin
     * @param type  action type; its key gets the owner's namespace
     */
    void register(Plugin owner, ActionType type);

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

    /**
     * Looks up a registered type (built-ins included).
     *
     * <pre>{@code registry.type("sound").map(ActionType::usage); }</pre>
     *
     * @param key full key, e.g. {@code sound} or {@code claudeduels:queue}
     * @return type
     */
    Optional<ActionType> type(String key);

    /**
     * Compiles action lines for standalone use. Never throws on bad lines; see {@link ActionScript#errors()}.
     *
     * <pre>{@code ActionScript s = registry.compile(this, getConfig().getStringList("on-kill")); }</pre>
     *
     * @param owner plugin that owns the script (namespace for {@code [open]}, log output)
     * @param lines action lines
     * @return script
     */
    ActionScript compile(Plugin owner, List<String> lines);

    /**
     * Compiles action lines for standalone use.
     *
     * <pre>{@code ActionScript s = registry.compile(this, "[sound] ui.button.click", "[close]"); }</pre>
     *
     * @param owner owning plugin
     * @param lines action lines
     * @return script
     */
    default ActionScript compile(Plugin owner, String... lines) {
        return compile(owner, Arrays.asList(lines));
    }

    /**
     * Compiles and runs lines once; problems are logged to the owner's logger (once per line).
     *
     * <pre>{@code registry.run(this, player, "[title] <gold>Victory!;<gray>GG -stay:3s", "[sound] ui.toast.challenge_complete"); }</pre>
     *
     * @param owner  owning plugin
     * @param player target player
     * @param lines  action lines
     */
    default void run(Plugin owner, Player player, String... lines) {
        run(owner, player, MenuContext.empty(), Arrays.asList(lines));
    }

    /**
     * Compiles and runs lines once with context data ({@code {arg:x}}, {@code {ctx:x}}).
     *
     * <pre>{@code registry.run(this, player, MenuContext.builder().arg("kills", "5").build(), List.of("[message] {arg:kills} kills!")); }</pre>
     *
     * @param owner   owning plugin
     * @param player  target player
     * @param context data
     * @param lines   action lines
     */
    void run(Plugin owner, Player player, MenuContext context, List<String> lines);
}
