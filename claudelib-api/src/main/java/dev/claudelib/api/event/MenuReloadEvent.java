package dev.claudelib.api.event;

import dev.claudelib.api.menu.LoadResult;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.Plugin;

/**
 * Fired after a plugin's menu directories were reloaded.
 *
 * <pre>{@code
 * @EventHandler
 * public void onReload(MenuReloadEvent e) {
 *     if (e.getOwner() == this) e.getResult().errors().forEach(err -> getLogger().warning(err.toString()));
 * }
 * }</pre>
 */
public final class MenuReloadEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();
    private final Plugin owner;
    private final LoadResult result;

    /**
     * @param owner  plugin whose menus were reloaded
     * @param result reload result
     */
    public MenuReloadEvent(Plugin owner, LoadResult result) {
        this.owner = owner;
        this.result = result;
    }

    /** @return plugin whose menus were reloaded */
    public Plugin getOwner() {
        return owner;
    }

    /** @return reload result */
    public LoadResult getResult() {
        return result;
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
