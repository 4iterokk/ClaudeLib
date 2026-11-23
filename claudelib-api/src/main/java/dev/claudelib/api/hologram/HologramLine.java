package dev.claudelib.api.hologram;

import java.util.Objects;
import org.bukkit.inventory.ItemStack;

/**
 * One line of a hologram: text or a floating item.
 *
 * <pre>{@code
 * List<HologramLine> lines = List.of(
 *         HologramLine.text("&6&lShop"),
 *         HologramLine.item(new ItemStack(Material.DIAMOND)),
 *         HologramLine.text("<gray>Online: %server_online%"));
 * }</pre>
 */
public sealed interface HologramLine permits HologramLine.Text, HologramLine.Item {

    /**
     * Text line. Any colour format (MiniMessage, {@code &a}, {@code &#0098FF}...) and PlaceholderAPI
     * {@code %...%}; on {@link HologramType#PACKET} also {@code {player}}, {@code {player_uuid}} and
     * {@code {player_displayname}} of the viewer.
     *
     * <pre>{@code HologramLine line = HologramLine.text("<aqua>Hello {player}"); }</pre>
     *
     * @param text text, {@code null} = empty line
     * @return the line
     */
    static HologramLine text(String text) {
        return new Text(text == null ? "" : text);
    }

    /**
     * Floating item line.
     *
     * <pre>{@code HologramLine line = HologramLine.item(new ItemStack(Material.EMERALD)); }</pre>
     *
     * @param item item (copied)
     * @return the line
     */
    static HologramLine item(ItemStack item) {
        return new Item(Objects.requireNonNull(item, "item").clone());
    }

    /**
     * Text line.
     *
     * <pre>{@code if (line instanceof HologramLine.Text t) { String raw = t.text(); } }</pre>
     *
     * @param text raw text
     */
    record Text(String text) implements HologramLine {
        public Text {
            Objects.requireNonNull(text, "text");
        }
    }

    /**
     * Item line.
     *
     * <pre>{@code if (line instanceof HologramLine.Item i) { Material m = i.item().getType(); } }</pre>
     *
     * @param item item; treat as read-only
     */
    record Item(ItemStack item) implements HologramLine {
        public Item {
            Objects.requireNonNull(item, "item");
        }
    }
}
