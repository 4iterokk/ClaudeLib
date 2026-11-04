package dev.claudelib.api.event;

import dev.claudelib.api.menu.CloseReason;
import dev.claudelib.api.menu.MenuSession;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Fired after a menu session ended.
 *
 * <pre>{@code
 * @EventHandler
 * public void onClose(MenuCloseEvent e) {
 *     if (e.getReason() == CloseReason.PLAYER) saveDraft(e.getSession());
 * }
 * }</pre>
 */
public final class MenuCloseEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();
    private final MenuSession session;
    private final CloseReason reason;

    /**
     * @param session ended session
     * @param reason  reason
     */
    public MenuCloseEvent(MenuSession session, CloseReason reason) {
        this.session = session;
        this.reason = reason;
    }

    /** @return the ended session */
    public MenuSession getSession() {
        return session;
    }

    /** @return why it ended */
    public CloseReason getReason() {
        return reason;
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
