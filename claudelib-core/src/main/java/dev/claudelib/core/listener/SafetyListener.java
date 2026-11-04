package dev.claudelib.core.listener;

import dev.claudelib.core.Core;
import dev.claudelib.core.item.MenuItemMarker;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/**
 * Defence in depth: menu items carry the {@code claudelib:menu_item} marker; any such item found
 * outside a menu is deleted. Also handles owning-plugin shutdown.
 */
public final class SafetyListener implements Listener {

    private final Core core;

    public SafetyListener(Core core) {
        this.core = core;
    }

    /** Removes marked items from a player's inventory and cursor. @return number removed */
    public static int purge(Player player) {
        int removed = 0;
        PlayerInventory inv = player.getInventory();
        ItemStack[] contents = inv.getContents();
        for (int i = 0; i < contents.length; i++) {
            if (MenuItemMarker.isMarked(contents[i])) {
                inv.setItem(i, null);
                removed++;
            }
        }
        if (MenuItemMarker.isMarked(player.getItemOnCursor())) {
            player.setItemOnCursor(null);
            removed++;
        }
        return removed;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        report(event.getPlayer(), purge(event.getPlayer()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player p) {
            report(p, purge(p));
            // The cursor is returned to the inventory after the event; sweep again next tick.
            if (core.plugin().isEnabled()) {
                Bukkit.getScheduler().runTask(core.plugin(), () -> {
                    if (p.isOnline()) {
                        report(p, purge(p));
                    }
                });
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (MenuItemMarker.isMarked(event.getItemDrop().getItemStack())) {
            event.getItemDrop().remove();
            report(event.getPlayer(), 1);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (MenuItemMarker.isMarked(event.getItem().getItemStack())) {
            event.setCancelled(true);
            event.getItem().remove();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPluginDisable(PluginDisableEvent event) {
        if (event.getPlugin() != core.plugin()) {
            core.unload(event.getPlugin());
        }
    }

    private void report(Player player, int removed) {
        if (removed > 0) {
            core.plugin().getLogger().warning("Removed " + removed + " leaked menu item(s) from " + player.getName());
        }
    }
}
