package dev.claudelib.api.event;

import dev.claudelib.api.menu.MenuContext;
import dev.claudelib.api.menu.MenuDefinition;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Fired before a menu opens (before its open requirement). Cancel to prevent opening.
 *
 * <pre>{@code
 * @EventHandler
 * public void onOpen(MenuOpenEvent e) {
 *     if (inCombat(e.getPlayer())) e.setCancelled(true);
 * }
 * }</pre>
 */
public final class MenuOpenEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private final MenuDefinition menu;
    private final MenuContext context;
    private boolean cancelled;

    /**
     * @param player  viewer
     * @param menu    menu
     * @param context context
     */
    public MenuOpenEvent(Player player, MenuDefinition menu, MenuContext context) {
        this.player = player;
        this.menu = menu;
        this.context = context;
    }

    /** @return viewer */
    public Player getPlayer() {
        return player;
    }

    /** @return menu being opened */
    public MenuDefinition getMenu() {
        return menu;
    }

    /** @return open context */
    public MenuContext getContext() {
        return context;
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
