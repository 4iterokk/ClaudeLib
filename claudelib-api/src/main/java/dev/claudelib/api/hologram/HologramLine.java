package dev.claudelib.api.hologram;

import java.util.Objects;
import org.bukkit.inventory.ItemStack;

/**
 * One line of a hologram: text or a floating item. Each line may have its own height; {@code 0} uses
 * {@link HologramSettings#lineSpacing()} (text) or {@link HologramSettings#itemLineHeight()} (item).
 *
 * <pre>{@code
 * List<HologramLine> lines = List.of(
 *         HologramLine.text("&6&lShop"),
 *         HologramLine.item(new ItemStack(Material.DIAMOND), 0.8),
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
        return text(text, 0);
    }

    /**
     * Text line with its own height.
     *
     * <pre>{@code HologramLine spacer = HologramLine.text("", 0.1); }</pre>
     *
     * @param text   text, {@code null} = empty line
     * @param height blocks the line takes (× {@code scale}); {@code 0} = {@link HologramSettings#lineSpacing()}
     * @return the line
     * @throws IllegalArgumentException if {@code height} is negative or not a number
     */
    static HologramLine text(String text, double height) {
        return new Text(text == null ? "" : text, height);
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
        return item(item, 0);
    }

    /**
     * Floating item line with its own height.
     *
     * <pre>{@code HologramLine line = HologramLine.item(new ItemStack(Material.EMERALD), 0.8); }</pre>
     *
     * @param item   item (copied)
     * @param height blocks the line takes (× {@code scale}); {@code 0} = {@link HologramSettings#itemLineHeight()}
     * @return the line
     * @throws IllegalArgumentException if {@code height} is negative or not a number
     */
    static HologramLine item(ItemStack item, double height) {
        return new Item(Objects.requireNonNull(item, "item").clone(), height);
    }

    /**
     * Own height of this line in blocks; {@code 0} = default from the settings.
     *
     * <pre>{@code double h = line.height(); }</pre>
     *
     * @return height, {@code >= 0}
     */
    double height();

    /**
     * Text line.
     *
     * <pre>{@code if (line instanceof HologramLine.Text t) { String raw = t.text(); } }</pre>
     *
     * @param text   raw text
     * @param height own height in blocks, {@code 0} = default
     */
    record Text(String text, double height) implements HologramLine {
        public Text {
            Objects.requireNonNull(text, "text");
            checkHeight(height);
        }

        /**
         * Text line with the default height.
         *
         * <pre>{@code new HologramLine.Text("Hi") }</pre>
         *
         * @param text raw text
         */
        public Text(String text) {
            this(text, 0);
        }
    }

    /**
     * Item line.
     *
     * <pre>{@code if (line instanceof HologramLine.Item i) { Material m = i.item().getType(); } }</pre>
     *
     * @param item   item; treat as read-only
     * @param height own height in blocks, {@code 0} = default
     */
    record Item(ItemStack item, double height) implements HologramLine {
        public Item {
            Objects.requireNonNull(item, "item");
            checkHeight(height);
        }

        /**
         * Item line with the default height.
         *
         * <pre>{@code new HologramLine.Item(new ItemStack(Material.EMERALD)) }</pre>
         *
         * @param item item; treat as read-only
         */
        public Item(ItemStack item) {
            this(item, 0);
        }
    }

    private static void checkHeight(double height) {
        if (!(height >= 0) || Double.isInfinite(height)) {
            throw new IllegalArgumentException("Line height must be >= 0, got " + height);
        }
    }
}
