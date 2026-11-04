package dev.claudelib.core.menu;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/** Holder of every ClaudeLib inventory. Menus are identified only by this holder, never by title. */
public final class ClaudeMenuHolder implements InventoryHolder {

    private final MenuSessionImpl session;
    private Inventory inventory;

    ClaudeMenuHolder(MenuSessionImpl session) {
        this.session = session;
    }

    void inventory(Inventory inventory) {
        this.inventory = inventory;
    }

    public MenuSessionImpl session() {
        return session;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
