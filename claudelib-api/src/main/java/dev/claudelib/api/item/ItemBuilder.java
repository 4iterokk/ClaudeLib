package dev.claudelib.api.item;

import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/**
 * Mutable, fluent item builder from {@link ItemBuilders}. Names and lore accept any ClaudeLib colour format
 * (MiniMessage, {@code &a}, {@code &#RRGGBB}) and are not italic unless the text says so. Not thread-safe;
 * {@link #build()} can be called many times and returns a new item each time.
 *
 * <pre>{@code
 * ItemBuilder base = ClaudeLib.api().itemBuilders().of(Material.PLAYER_HEAD).skullOwner("{player}");
 * ItemStack head = base.copy().viewer(player).name("<aqua>%player_name%").build();
 * }</pre>
 */
public interface ItemBuilder {

    /** @param material new material; meta is converted where possible @return this */
    ItemBuilder material(Material material);

    /** @param amount stack size, clamped to 1..99 @return this */
    ItemBuilder amount(int amount);

    /** @param name display name (coloured on build), {@code null} = keep the base name @return this */
    ItemBuilder name(String name);

    /** @param lines lore lines, replacing any lore; a line with {@code \n} becomes several @return this */
    ItemBuilder lore(List<String> lines);

    /** @param lines lore lines, replacing any lore @return this */
    ItemBuilder lore(String... lines);

    /** @param lines lines appended to the lore set so far @return this */
    ItemBuilder addLore(String... lines);

    /** @param glow enchantment glint override @return this */
    ItemBuilder glow(boolean glow);

    /** @param enchantment enchantment @param level level, unsafe levels allowed @return this */
    ItemBuilder enchant(Enchantment enchantment, int level);

    /** @param flags item flags to add @return this */
    ItemBuilder flags(ItemFlag... flags);

    /** @param flags item flags to add @return this */
    ItemBuilder flags(Collection<ItemFlag> flags);

    /** @param unbreakable unbreakable @return this */
    ItemBuilder unbreakable(boolean unbreakable);

    /** @param hide hide the whole tooltip @return this */
    ItemBuilder hideTooltip(boolean hide);

    /** @param data custom model data @return this */
    ItemBuilder customModelData(int data);

    /** @param model item model key (1.21.4) @return this */
    ItemBuilder itemModel(NamespacedKey model);

    /** @param color colour of leather armour or potions; ignored for other items @return this */
    ItemBuilder color(Color color);

    /** @param owner skull owner: name, uuid, {@code texture:<base64>} or {@code url:<textures url>} @return this */
    ItemBuilder skullOwner(String owner);

    /**
     * Stores a persistent data value on the item.
     *
     * <pre>{@code builder.pdc(new NamespacedKey(this, "trap"), PersistentDataType.STRING, "default") }</pre>
     *
     * @param key   key
     * @param type  data type
     * @param value value
     * @param <P>   primitive type
     * @param <C>   complex type
     * @return this
     */
    <P, C> ItemBuilder pdc(NamespacedKey key, PersistentDataType<P, C> type, C value);

    /** @param editor runs on the final meta at {@link #build()}, after everything else @return this */
    ItemBuilder meta(Consumer<ItemMeta> editor);

    /** @param viewer player whose PlaceholderAPI values fill name and lore, {@code null} = none @return this */
    ItemBuilder viewer(Player viewer);

    /** @return an independent copy of this builder */
    ItemBuilder copy();

    /** @return a new item */
    ItemStack build();
}
