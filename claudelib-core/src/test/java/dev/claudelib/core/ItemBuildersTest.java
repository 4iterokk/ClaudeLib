package dev.claudelib.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.claudelib.api.ClaudeLib;
import dev.claudelib.api.item.ItemBuilder;
import dev.claudelib.api.item.ItemBuilders;
import dev.claudelib.api.item.ItemTemplate;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;

class ItemBuildersTest extends CoreTestBase {

    private static String plain(Component c) {
        return PlainTextComponentSerializer.plainText().serialize(c);
    }

    private ItemBuilders items() {
        return core.itemBuilders();
    }

    @Test
    void exposedThroughApi() {
        assertSame(core.itemBuilders(), ClaudeLib.api().itemBuilders());
    }

    @Test
    void buildsNameLoreAndMeta() {
        NamespacedKey key = new NamespacedKey(owner, "kind");
        ItemStack item = items().of(Material.DIAMOND_SWORD)
                .amount(200)
                .name("&cBlade")
                .lore("<gray>one\ntwo")
                .addLore("three")
                .glow(true)
                .unbreakable(true)
                .flags(ItemFlag.HIDE_ENCHANTS)
                .pdc(key, PersistentDataType.STRING, "trap")
                .meta(m -> m.setMaxStackSize(5))
                .build();
        ItemMeta meta = item.getItemMeta();
        assertEquals(Material.DIAMOND_SWORD, item.getType());
        assertEquals(99, item.getAmount());
        assertEquals("Blade", plain(meta.displayName()));
        assertEquals(TextDecoration.State.FALSE, meta.displayName().decoration(TextDecoration.ITALIC));
        assertEquals(List.of("one", "two", "three"), meta.lore().stream().map(ItemBuildersTest::plain).toList());
        assertTrue(meta.getEnchantmentGlintOverride());
        assertTrue(meta.isUnbreakable());
        assertTrue(meta.hasItemFlag(ItemFlag.HIDE_ENCHANTS));
        assertEquals("trap", meta.getPersistentDataContainer().get(key, PersistentDataType.STRING));
        assertEquals(5, meta.getMaxStackSize());
    }

    @Test
    void copyIsIndependent() {
        ItemBuilder base = items().of(Material.PAPER).name("base");
        ItemBuilder copy = base.copy().name("copy").glow(true);
        assertEquals("base", plain(base.build().getItemMeta().displayName()));
        assertFalse(base.build().getItemMeta().hasEnchantmentGlintOverride());
        assertEquals("copy", plain(copy.build().getItemMeta().displayName()));
    }

    @Test
    void refusesNonItems() {
        assertThrows(IllegalArgumentException.class, () -> items().of(Material.AIR));
        assertThrows(IllegalArgumentException.class, () -> items().of(new ItemStack(Material.AIR)));
        assertThrows(IllegalArgumentException.class, () -> items().of(ItemTemplate.source()));
    }

    @Test
    void fromConfigReadsKeysAndSkipsBadValues() {
        YamlConfiguration yml = new YamlConfiguration();
        yml.set("wall.material", "leather_chestplate");
        yml.set("wall.amount", 3);
        yml.set("wall.display_name", "<green>Wall");
        yml.set("wall.lore", List.of("a", "b"));
        yml.set("wall.enchanted", true);
        yml.set("wall.flags", List.of("hide_attributes", "NOT_A_FLAG"));
        yml.set("wall.color", "255,0,0");
        yml.set("wall.custom_model_data", 7);
        ItemStack item = items().fromConfig(yml.getConfigurationSection("wall"), Material.STONE).build();
        ItemMeta meta = item.getItemMeta();
        assertEquals(Material.LEATHER_CHESTPLATE, item.getType());
        assertEquals(3, item.getAmount());
        assertEquals("Wall", plain(meta.displayName()));
        assertEquals(2, meta.lore().size());
        assertTrue(meta.getEnchantmentGlintOverride());
        assertTrue(meta.hasItemFlag(ItemFlag.HIDE_ATTRIBUTES));
        assertEquals(Color.fromRGB(255, 0, 0), ((LeatherArmorMeta) meta).getColor());

        yml.set("bad.material", "not_a_material");
        assertEquals(Material.STONE, items().fromConfig(yml.getConfigurationSection("bad"), Material.STONE)
                .build().getType());
        assertEquals(Material.STONE, items().fromConfig(null, Material.STONE).build().getType());
    }

    @Test
    void fromTemplate() {
        ItemStack item = items().of(ItemTemplate.of(Material.EMERALD).name("<green>Shop").amount(4)).build();
        assertEquals(Material.EMERALD, item.getType());
        assertEquals(4, item.getAmount());
        assertEquals("Shop", plain(item.getItemMeta().displayName()));
    }
}
