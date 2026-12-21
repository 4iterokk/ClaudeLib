package dev.claudelib.api.item;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;

/**
 * Factory for {@link ItemBuilder}s: real items for players (kits, rewards, plugin items), with ClaudeLib
 * colours in names and lore. Obtain it with {@code ClaudeLib.api().itemBuilders()}.
 *
 * <pre>{@code
 * ItemStack trap = ClaudeLib.api().itemBuilders().of(Material.NETHERITE_SCRAP)
 *         .name("&#FF5555Trap")
 *         .lore("<gray>Right-click to place")
 *         .glow(true)
 *         .build();
 * }</pre>
 */
public interface ItemBuilders {

    /**
     * Builder for a new item.
     *
     * <pre>{@code ItemBuilder b = ClaudeLib.api().itemBuilders().of(Material.DIAMOND_SWORD); }</pre>
     *
     * @param material item material
     * @return builder
     * @throws IllegalArgumentException if {@code material} is not an item
     */
    ItemBuilder of(Material material);

    /**
     * Builder starting from a copy of an existing item (meta included).
     *
     * <pre>{@code ItemStack renamed = itemBuilders.of(hand).name("<gold>Renamed").build(); }</pre>
     *
     * @param base item to copy, not air
     * @return builder
     * @throws IllegalArgumentException if {@code base} is air
     */
    ItemBuilder of(ItemStack base);

    /**
     * Builder from an {@link ItemTemplate} (the menu item format). Placeholders are not resolved;
     * {@code source} and other menu-only special templates are refused.
     *
     * <pre>{@code ItemStack icon = itemBuilders.of(ItemTemplate.of(Material.EMERALD).name("<green>Shop")).build(); }</pre>
     *
     * @param template template
     * @return builder
     * @throws IllegalArgumentException for templates that only work inside menus
     */
    ItemBuilder of(ItemTemplate template);

    /**
     * Builder from a config section. Keys: {@code material}, {@code amount}, {@code name} (or
     * {@code display_name}), {@code lore}, {@code glow} (or {@code enchanted}), {@code enchantments} (map
     * {@code key: level} or list {@code "key:level"}), {@code flags}, {@code unbreakable}, {@code hide_tooltip},
     * {@code custom_model_data}, {@code item_model}, {@code color} ({@code #RRGGBB} or {@code r,g,b}),
     * {@code skull_owner}. Unknown or invalid values are skipped.
     *
     * <pre>{@code
     * ItemStack wall = itemBuilders.fromConfig(getConfig().getConfigurationSection("items.wall"), Material.STONE)
     *         .build();
     * }</pre>
     *
     * @param section  section, {@code null} = just {@code fallback}
     * @param fallback material when {@code material} is missing or invalid
     * @return builder
     */
    ItemBuilder fromConfig(ConfigurationSection section, Material fallback);
}
