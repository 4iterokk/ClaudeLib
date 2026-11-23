package dev.claudelib.core.listener;

import dev.claudelib.core.hologram.HologramServiceImpl;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemDespawnEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;

/** Hologram clicks, protection of hologram entities and viewer bookkeeping. */
public final class HologramListener implements Listener {

    private final HologramServiceImpl holograms;

    public HologramListener(HologramServiceImpl holograms) {
        this.holograms = holograms;
    }

    // ---- clicks (server entities) ----------------------------------------------------------

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEntityEvent event) {
        holograms.target(event.getRightClicked()).ifPresent(t -> {
            event.setCancelled(true);
            if (event.getHand() == EquipmentSlot.HAND) {
                holograms.click(event.getPlayer(), t, false);
            }
        });
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        holograms.target(event.getAttacked()).ifPresent(t -> {
            event.setCancelled(true);
            holograms.click(event.getPlayer(), t, true);
        });
    }

    // ---- protection ------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (HologramServiceImpl.isHologramEntity(event.getItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onHopper(InventoryPickupItemEvent event) {
        if (HologramServiceImpl.isHologramEntity(event.getItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onMerge(ItemMergeEvent event) {
        if (HologramServiceImpl.isHologramEntity(event.getEntity()) || HologramServiceImpl.isHologramEntity(event.getTarget())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDespawn(ItemDespawnEvent event) {
        if (HologramServiceImpl.isHologramEntity(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (HologramServiceImpl.isHologramEntity(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    // ---- viewers ---------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        holograms.onJoin(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        holograms.forget(event.getPlayer(), true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        holograms.forget(event.getPlayer(), false);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        holograms.forget(event.getPlayer(), false);
    }
}
