package dev.trellis.core.menu;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/** Holder lookup without block-state snapshots (Paper), with a fallback for test servers. */
public final class Holders {

    private Holders() {
    }

    public static InventoryHolder of(Inventory inventory) {
        if (inventory == null) {
            return null;
        }
        try {
            return inventory.getHolder(false);
        } catch (RuntimeException e) { // e.g. MockBukkit: getHolder(boolean) not implemented
            return inventory.getHolder();
        }
    }

    public static TrellisMenuHolder menu(Inventory inventory) {
        return of(inventory) instanceof TrellisMenuHolder h ? h : null;
    }
}
