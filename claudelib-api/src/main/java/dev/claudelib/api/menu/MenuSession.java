package dev.claudelib.api.menu;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

/**
 * A menu currently open for one player. All methods must be called on the main thread.
 *
 * <pre>{@code
 * menus.session(player).ifPresent(s -> {
 *     s.setState("tab", "2");
 *     s.refresh();
 * });
 * }</pre>
 */
public interface MenuSession {

    /** @return the viewer */
    Player player();

    /** @return the menu shown */
    MenuDefinition menu();

    /** @return data passed on open */
    MenuContext context();

    /** @return the backing inventory (do not modify directly) */
    Inventory inventory();

    /** @return current page, 1-based */
    int page();

    /** @return number of pages, at least 1 */
    int maxPage();

    /**
     * Switches page (clamped to {@code 1..maxPage}) and re-renders.
     *
     * <pre>{@code session.setPage(3); }</pre>
     *
     * @param page 1-based page
     */
    void setPage(int page);

    /**
     * Next page if there is one.
     *
     * <pre>{@code if (!session.nextPage()) player.sendMessage("Last page"); }</pre>
     *
     * @return whether the page changed
     */
    boolean nextPage();

    /**
     * Previous page if there is one.
     *
     * <pre>{@code session.previousPage(); }</pre>
     *
     * @return whether the page changed
     */
    boolean previousPage();

    /**
     * Session-local variable ({@code {state:key}}, {@code [set_state] key=value}).
     *
     * <pre>{@code String tab = session.state("tab").orElse("1"); }</pre>
     *
     * @param key key
     * @return value
     */
    Optional<String> state(String key);

    /**
     * Sets a session-local variable. Call {@link #refresh()} to show the change.
     *
     * <pre>{@code session.setState("tab", "2"); session.refresh(); }</pre>
     *
     * @param key   key
     * @param value value, or {@code null} to remove
     */
    void setState(String key, String value);

    /** @return all state variables (unmodifiable view) */
    Map<String, String> states();

    /**
     * Re-renders all items (and the title if it changed).
     *
     * <pre>{@code session.refresh(); }</pre>
     */
    void refresh();

    /**
     * Closes the menu (runs {@code close_commands}). Deferred to the next tick inside click handlers.
     *
     * <pre>{@code session.close(); }</pre>
     */
    void close();

    /** @return whether this session is still the player's open menu */
    boolean isOpen();

    /** @return menus that {@code [back]} would return to, most recent last */
    List<MenuId> history();

    /**
     * Key of the item rendered in a slot.
     *
     * <pre>{@code session.itemKeyAt(49); // Optional[close] }</pre>
     *
     * @param slot raw top-inventory slot
     * @return item key, empty for empty slots and pagination entries
     */
    Optional<String> itemKeyAt(int slot);

    /**
     * Whether the menu's opening animation ({@code animation:}) is still playing.
     *
     * <pre>{@code if (session.isAnimating()) session.skipAnimation(); }</pre>
     *
     * @return {@code true} while some animated slots are not shown yet
     */
    default boolean isAnimating() {
        return false;
    }

    /**
     * Shows all remaining animated slots at once and ends the animation (runs {@code finish_commands}).
     * Does nothing when no animation is playing.
     *
     * <pre>{@code session.skipAnimation(); }</pre>
     */
    default void skipAnimation() {
    }
}
