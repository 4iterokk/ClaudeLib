package dev.claudelib.api.hologram;

import dev.claudelib.api.menu.TextFormat;
import java.util.Objects;
import org.bukkit.Color;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;

/**
 * Immutable hologram settings. Usually set through the shortcut methods of
 * {@link HologramDefinition.Builder}. Keys marked "display" apply to {@link HologramType#DISPLAY} and
 * {@link HologramType#PACKET} and are ignored by {@link HologramType#ARMOR_STAND}.
 *
 * <pre>{@code
 * HologramSettings s = HologramSettings.builder().lineSpacing(0.3).viewDistance(32).shadow(true).build();
 * }</pre>
 *
 * @param lineSpacing      vertical distance between text lines in blocks (default 0.27)
 * @param itemLineHeight   vertical space an item line takes in blocks (default 0.55)
 * @param viewDistance     blocks; players farther away do not see the hologram (default 48)
 * @param updateInterval   ticks between automatic text refreshes (placeholders); 0 = static (default 0)
 * @param updateRange      blocks; automatic refreshes only reach players this close, 0 = no limit (default 0)
 * @param visibleByDefault whether every player sees it unless {@link Hologram#hide hidden} (default true)
 * @param textFormat       text format of lines (default {@link TextFormat#AUTO})
 * @param billboard        display: rotation towards the viewer (default {@link Display.Billboard#CENTER})
 * @param background       display: text background colour with alpha, {@code null} = vanilla default
 * @param shadow           display: text shadow (default false)
 * @param seeThrough       display: visible through blocks (default false)
 * @param scale            display: size multiplier, also scales line spacing (default 1)
 * @param alignment        display: alignment of text containing {@code \n} (default CENTER)
 * @param clickWidth       width in blocks of the click box of each line (default 1.5)
 */
public record HologramSettings(double lineSpacing, double itemLineHeight, int viewDistance, int updateInterval,
                               int updateRange, boolean visibleByDefault, TextFormat textFormat,
                               Display.Billboard billboard, Color background, boolean shadow, boolean seeThrough,
                               float scale, TextDisplay.TextAlignment alignment, float clickWidth) {

    public HologramSettings {
        Objects.requireNonNull(textFormat, "textFormat");
        Objects.requireNonNull(billboard, "billboard");
        Objects.requireNonNull(alignment, "alignment");
        if (lineSpacing <= 0 || itemLineHeight <= 0 || scale <= 0 || clickWidth <= 0) {
            throw new IllegalArgumentException("lineSpacing, itemLineHeight, scale and clickWidth must be > 0");
        }
        if (viewDistance < 1 || updateInterval < 0 || updateRange < 0) {
            throw new IllegalArgumentException("viewDistance must be >= 1, updateInterval and updateRange >= 0");
        }
    }

    /**
     * Settings without an update range ({@code updateRange = 0}); kept so code compiled against 2.0 still links.
     * Prefer {@link #builder()}.
     *
     * <pre>{@code HologramSettings s = HologramSettings.builder().updateInterval(20).build(); }</pre>
     *
     * @param lineSpacing      see the record components
     * @param itemLineHeight   see the record components
     * @param viewDistance     see the record components
     * @param updateInterval   see the record components
     * @param visibleByDefault see the record components
     * @param textFormat       see the record components
     * @param billboard        see the record components
     * @param background       see the record components
     * @param shadow           see the record components
     * @param seeThrough       see the record components
     * @param scale            see the record components
     * @param alignment        see the record components
     * @param clickWidth       see the record components
     */
    public HologramSettings(double lineSpacing, double itemLineHeight, int viewDistance, int updateInterval,
                            boolean visibleByDefault, TextFormat textFormat, Display.Billboard billboard,
                            Color background, boolean shadow, boolean seeThrough, float scale,
                            TextDisplay.TextAlignment alignment, float clickWidth) {
        this(lineSpacing, itemLineHeight, viewDistance, updateInterval, 0, visibleByDefault, textFormat, billboard,
                background, shadow, seeThrough, scale, alignment, clickWidth);
    }

    /**
     * Default settings.
     *
     * <pre>{@code HologramSettings s = HologramSettings.defaults(); }</pre>
     *
     * @return defaults
     */
    public static HologramSettings defaults() {
        return builder().build();
    }

    /**
     * New builder with defaults.
     *
     * <pre>{@code HologramSettings s = HologramSettings.builder().shadow(true).build(); }</pre>
     *
     * @return builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Builder pre-filled with these settings.
     *
     * <pre>{@code HologramSettings bigger = settings.toBuilder().scale(2f).build(); }</pre>
     *
     * @return builder
     */
    public Builder toBuilder() {
        Builder b = new Builder();
        b.lineSpacing = lineSpacing;
        b.itemLineHeight = itemLineHeight;
        b.viewDistance = viewDistance;
        b.updateInterval = updateInterval;
        b.updateRange = updateRange;
        b.visibleByDefault = visibleByDefault;
        b.textFormat = textFormat;
        b.billboard = billboard;
        b.background = background;
        b.shadow = shadow;
        b.seeThrough = seeThrough;
        b.scale = scale;
        b.alignment = alignment;
        b.clickWidth = clickWidth;
        return b;
    }

    /**
     * Builder for {@link HologramSettings}; method names mirror the record components.
     *
     * <pre>{@code HologramSettings.builder().updateInterval(20).billboard(Display.Billboard.VERTICAL).build(); }</pre>
     */
    public static final class Builder {
        private double lineSpacing = 0.27;
        private double itemLineHeight = 0.55;
        private int viewDistance = 48;
        private int updateInterval;
        private int updateRange;
        private boolean visibleByDefault = true;
        private TextFormat textFormat = TextFormat.AUTO;
        private Display.Billboard billboard = Display.Billboard.CENTER;
        private Color background;
        private boolean shadow;
        private boolean seeThrough;
        private float scale = 1f;
        private TextDisplay.TextAlignment alignment = TextDisplay.TextAlignment.CENTER;
        private float clickWidth = 1.5f;

        private Builder() {
        }

        /** @param v blocks between text lines @return this */
        public Builder lineSpacing(double v) {
            this.lineSpacing = v;
            return this;
        }

        /** @param v blocks an item line takes @return this */
        public Builder itemLineHeight(double v) {
            this.itemLineHeight = v;
            return this;
        }

        /** @param v view distance in blocks @return this */
        public Builder viewDistance(int v) {
            this.viewDistance = v;
            return this;
        }

        /** @param v ticks between text refreshes, 0 = static @return this */
        public Builder updateInterval(int v) {
            this.updateInterval = v;
            return this;
        }

        /**
         * Automatic refreshes ({@link #updateInterval}) only reach players within this many blocks; 0 = no limit.
         * {@code ARMOR_STAND} and {@code DISPLAY} skip the refresh while nobody is this close.
         *
         * @param v update range in blocks
         * @return this
         */
        public Builder updateRange(int v) {
            this.updateRange = v;
            return this;
        }

        /** @param v visible to everyone unless hidden @return this */
        public Builder visibleByDefault(boolean v) {
            this.visibleByDefault = v;
            return this;
        }

        /** @param v text format @return this */
        public Builder textFormat(TextFormat v) {
            this.textFormat = v;
            return this;
        }

        /** @param v billboard @return this */
        public Builder billboard(Display.Billboard v) {
            this.billboard = v;
            return this;
        }

        /** @param v background colour with alpha ({@code Color.fromARGB(...)}), null = default @return this */
        public Builder background(Color v) {
            this.background = v;
            return this;
        }

        /** @param v text shadow @return this */
        public Builder shadow(boolean v) {
            this.shadow = v;
            return this;
        }

        /** @param v visible through blocks @return this */
        public Builder seeThrough(boolean v) {
            this.seeThrough = v;
            return this;
        }

        /** @param v size multiplier @return this */
        public Builder scale(float v) {
            this.scale = v;
            return this;
        }

        /** @param v text alignment @return this */
        public Builder alignment(TextDisplay.TextAlignment v) {
            this.alignment = v;
            return this;
        }

        /** @param v click box width in blocks @return this */
        public Builder clickWidth(float v) {
            this.clickWidth = v;
            return this;
        }

        /** @return the settings */
        public HologramSettings build() {
            return new HologramSettings(lineSpacing, itemLineHeight, viewDistance, updateInterval, updateRange,
                    visibleByDefault,
                    textFormat, billboard, background, shadow, seeThrough, scale, alignment, clickWidth);
        }
    }
}
