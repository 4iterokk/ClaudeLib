package dev.claudelib.core.item;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/** PDC marker {@code claudelib:menu_item} carried by every rendered menu item. */
public final class MenuItemMarker {

    public static final NamespacedKey KEY = new NamespacedKey("claudelib", "menu_item");

    private MenuItemMarker() {
    }

    public static void mark(ItemMeta meta) {
        meta.getPersistentDataContainer().set(KEY, PersistentDataType.BYTE, (byte) 1);
    }

    public static boolean isMarked(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) {
            return false;
        }
        return stack.getItemMeta().getPersistentDataContainer().has(KEY, PersistentDataType.BYTE);
    }
}
