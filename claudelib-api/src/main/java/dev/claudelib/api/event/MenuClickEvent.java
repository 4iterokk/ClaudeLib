package dev.claudelib.api.event;

import dev.claudelib.api.menu.ClickKind;
import dev.claudelib.api.menu.MenuSession;
import java.util.Optional;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.event.inventory.ClickType;

/**
 * Fired when a player clicks a slot of a menu, before requirements and actions. Cancelling skips
 * the item's handlers. The underlying inventory click is always cancelled regardless.
 *
 * <pre>{@code
 * @EventHandler
 * public void onClick(MenuClickEvent e) {
 *     getLogger().info(e.getSession().player().getName() + " clicked " + e.getItemKey().orElse("-"));
 * }
 * }</pre>
 */
public final class MenuClickEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();
    private final MenuSession session;
    private final int slot;
    private final ClickType clickType;
    private final String itemKey;
    private boolean cancelled;

    /**
     * @param session   session
     * @param slot      raw slot
     * @param clickType Bukkit click type
     * @param itemKey   item key or {@code null}
     */
    public MenuClickEvent(MenuSession session, int slot, ClickType clickType, String itemKey) {
        this.session = session;
        this.slot = slot;
        this.clickType = clickType;
        this.itemKey = itemKey;
    }

    /** @return session */
    public MenuSession getSession() {
        return session;
    }

    /** @return raw top-inventory slot */
    public int getSlot() {
        return slot;
    }

    /** @return Bukkit click type */
    public ClickType getClickType() {
        return clickType;
    }

    /** @return specific ClaudeLib click kind */
    public Optional<ClickKind> getClickKind() {
        return ClickKind.of(clickType);
    }

    /** @return clicked item's key, empty for empty slots and pagination entries */
    public Optional<String> getItemKey() {
        return Optional.ofNullable(itemKey);
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    /** @return handler list */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
