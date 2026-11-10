package dev.claudelib.api.action;

import dev.claudelib.api.menu.ConfigError;
import dev.claudelib.api.menu.MenuContext;
import java.util.List;
import org.bukkit.entity.Player;

/**
 * Pre-compiled list of action lines that runs anywhere: in a menu, or standalone from your own
 * plugin (rewards, kill streaks, join messages...). Compile once (e.g. on config load), run often.
 *
 * <pre>{@code
 * // config.yml: reward-actions: ["[sound] entity.player.levelup -p:2", "[title] <gold>Level up! -stay:2s"]
 * ActionScript reward = ClaudeLib.api().actions().compile(this, getConfig().getStringList("reward-actions"));
 * reward.errors().forEach(e -> getLogger().warning(e.toString()));
 *
 * reward.run(player);                                                    // {player} etc. resolved
 * reward.run(player, MenuContext.builder().arg("level", "5").build());   // + {arg:level}
 * }</pre>
 *
 * Bad lines are reported in {@link #errors()} and skipped; the rest still run. Outside a menu,
 * {@link ActionContext#menu()} is a virtual empty menu of the owning plugin, menu-only actions
 * ({@code [page]}, {@code [refresh]}, {@code [back]}, {@code [set_state]}) do nothing, and
 * {@code [open] id} opens menus of the owning plugin. An {@code ActionScript} is also a
 * {@link ClickAction}, so it can be used in menu builders.
 */
public interface ActionScript extends ClickAction {

    /** @return the source lines */
    List<String> lines();

    /**
     * Problems found while compiling; path is {@code actions[index]}.
     *
     * @return errors and warnings
     */
    List<ConfigError> errors();

    /** @return whether no line had an {@link ConfigError.Severity#ERROR} */
    boolean valid();

    /**
     * Runs all lines for a player. Safe to call from any thread (switches to the main thread).
     *
     * <pre>{@code script.run(player); }</pre>
     *
     * @param player target player
     */
    default void run(Player player) {
        run(player, MenuContext.empty());
    }

    /**
     * Runs all lines with extra data: {@code {arg:x}} and {@code {ctx:x}} placeholders, and
     * {@link ActionContext#context()} in custom handlers.
     *
     * <pre>{@code script.run(player, MenuContext.builder().arg("amount", "5").build()); }</pre>
     *
     * @param player  target player
     * @param context data
     */
    void run(Player player, MenuContext context);
}
