package dev.claudelib.api.menu;

/**
 * Outcome of {@link MenuService#open}.
 *
 * <pre>{@code if (menus.open(player, id) == OpenResult.DENIED) { ... } }</pre>
 */
public enum OpenResult {
    /** The menu is now open. */
    OPENED,
    /** Opening was deferred to the next tick (called from a click handler or off the main thread). */
    SCHEDULED,
    /** The {@code open_requirement} failed; its deny actions ran. */
    DENIED,
    /** A {@link dev.claudelib.api.event.MenuOpenEvent} listener cancelled it. */
    CANCELLED
}
