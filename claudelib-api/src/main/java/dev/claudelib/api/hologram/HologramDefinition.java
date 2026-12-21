package dev.claudelib.api.hologram;

import dev.claudelib.api.ClaudeLib;
import dev.claudelib.api.menu.TextFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/**
 * Immutable description of a hologram. Build it with {@link Hologram#builder(Plugin, String)} and
 * spawn it with {@link HologramService#spawn(HologramDefinition)} (or {@link Builder#spawn()}).
 *
 * <pre>{@code
 * HologramDefinition def = Hologram.builder(this, "welcome")
 *         .type(HologramType.DISPLAY)
 *         .location(spawnLocation)
 *         .line("<gradient:#ff5555:#ffaa00>Welcome!")
 *         .build();
 * Hologram holo = ClaudeLib.api().holograms().spawn(def);
 * }</pre>
 *
 * @param owner    owning plugin; its holograms are removed when it disables
 * @param id       id, {@code [a-z0-9_-]+}, unique per owner
 * @param type     backend
 * @param location location of the top line
 * @param lines    lines, top to bottom
 * @param settings settings
 * @param onClick  optional Java click handler
 * @param actions  action lines ({@code [message] hi}) run on click, after {@code onClick}
 */
public record HologramDefinition(Plugin owner, String id, HologramType type, Location location,
                                 List<HologramLine> lines, HologramSettings settings,
                                 Optional<HologramClickHandler> onClick, List<String> actions) {

    private static final Pattern ID = Pattern.compile("[a-z0-9_-]+");

    public HologramDefinition {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(onClick, "onClick");
        if (id == null || !ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Invalid hologram id '" + id + "', expected [a-z0-9_-]+");
        }
        if (location == null || location.getWorld() == null) {
            throw new IllegalArgumentException("Hologram '" + id + "' needs a location with a world");
        }
        location = location.clone();
        lines = List.copyOf(lines);
        actions = List.copyOf(actions);
    }

    /**
     * Whether clicking does anything.
     *
     * <pre>{@code boolean clickable = def.clickable(); }</pre>
     *
     * @return true if a handler or actions are set
     */
    public boolean clickable() {
        return onClick.isPresent() || !actions.isEmpty();
    }

    /**
     * Fluent builder. Obtain it with {@link Hologram#builder(Plugin, String)}.
     *
     * <pre>{@code
     * Hologram holo = Hologram.builder(this, "shop")
     *         .type(HologramType.PACKET)
     *         .location(loc)
     *         .line("&6&lShop")
     *         .item(new ItemStack(Material.EMERALD))
     *         .line("<gray>Hello {player}")
     *         .actions("[open] shop")
     *         .spawn();
     * }</pre>
     */
    public static final class Builder {
        private final Plugin owner;
        private final String id;
        private HologramType type = HologramType.DISPLAY;
        private Location location;
        private final List<HologramLine> lines = new ArrayList<>();
        private HologramSettings.Builder settings = HologramSettings.builder();
        private HologramClickHandler onClick;
        private final List<String> actions = new ArrayList<>();

        Builder(Plugin owner, String id) {
            this.owner = Objects.requireNonNull(owner, "owner");
            this.id = id;
        }

        /** @param type backend (default {@link HologramType#DISPLAY}) @return this */
        public Builder type(HologramType type) {
            this.type = Objects.requireNonNull(type, "type");
            return this;
        }

        /** @param location location of the top line @return this */
        public Builder location(Location location) {
            this.location = location;
            return this;
        }

        /** @param text text line appended at the bottom @return this */
        public Builder line(String text) {
            lines.add(HologramLine.text(text));
            return this;
        }

        /** @param texts text lines appended at the bottom @return this */
        public Builder lines(String... texts) {
            Arrays.stream(texts).forEach(this::line);
            return this;
        }

        /** @param texts text lines appended at the bottom @return this */
        public Builder lines(List<String> texts) {
            texts.forEach(this::line);
            return this;
        }

        /** @param item item line appended at the bottom @return this */
        public Builder item(ItemStack item) {
            lines.add(HologramLine.item(item));
            return this;
        }

        /** @param line any line appended at the bottom @return this */
        public Builder line(HologramLine line) {
            lines.add(Objects.requireNonNull(line, "line"));
            return this;
        }

        /** @param settings replaces all settings @return this */
        public Builder settings(HologramSettings settings) {
            this.settings = settings.toBuilder();
            return this;
        }

        /** @param edit edits settings in place, e.g. {@code s -> s.scale(2f)} @return this */
        public Builder settings(UnaryOperator<HologramSettings.Builder> edit) {
            this.settings = edit.apply(settings);
            return this;
        }

        /** @param v blocks between text lines @return this */
        public Builder lineSpacing(double v) {
            settings.lineSpacing(v);
            return this;
        }

        /** @param v view distance in blocks @return this */
        public Builder viewDistance(int v) {
            settings.viewDistance(v);
            return this;
        }

        /** @param ticks ticks between automatic placeholder refreshes, 0 = static @return this */
        public Builder updateInterval(int ticks) {
            settings.updateInterval(ticks);
            return this;
        }

        /**
         * Automatic placeholder refreshes only reach players within this many blocks; 0 = no limit (default).
         *
         * <pre>{@code Hologram.builder(this, "top").updateInterval(20).updateRange(16) }</pre>
         *
         * @param blocks update range in blocks
         * @return this
         */
        public Builder updateRange(int blocks) {
            settings.updateRange(blocks);
            return this;
        }

        /** @param v visible to everyone unless hidden (default true) @return this */
        public Builder visibleByDefault(boolean v) {
            settings.visibleByDefault(v);
            return this;
        }

        /** @param v text format @return this */
        public Builder textFormat(TextFormat v) {
            settings.textFormat(v);
            return this;
        }

        /** @param v display billboard @return this */
        public Builder billboard(Display.Billboard v) {
            settings.billboard(v);
            return this;
        }

        /** @param v display background with alpha, null = default @return this */
        public Builder background(Color v) {
            settings.background(v);
            return this;
        }

        /** @param v display text shadow @return this */
        public Builder shadow(boolean v) {
            settings.shadow(v);
            return this;
        }

        /** @param v display visible through blocks @return this */
        public Builder seeThrough(boolean v) {
            settings.seeThrough(v);
            return this;
        }

        /** @param v display size multiplier @return this */
        public Builder scale(float v) {
            settings.scale(v);
            return this;
        }

        /** @param v display text alignment @return this */
        public Builder alignment(TextDisplay.TextAlignment v) {
            settings.alignment(v);
            return this;
        }

        /** @param handler Java click handler (main thread) @return this */
        public Builder onClick(HologramClickHandler handler) {
            this.onClick = handler;
            return this;
        }

        /** @param lines action lines run on click, e.g. {@code "[message] <green>Hi {player}"} @return this */
        public Builder actions(String... lines) {
            actions.addAll(Arrays.asList(lines));
            return this;
        }

        /** @param lines action lines run on click @return this */
        public Builder actions(List<String> lines) {
            actions.addAll(lines);
            return this;
        }

        /** @return the immutable definition */
        public HologramDefinition build() {
            return new HologramDefinition(owner, id, type, location, lines, settings.build(),
                    Optional.ofNullable(onClick), actions);
        }

        /**
         * Builds and spawns via {@code ClaudeLib.api().holograms().spawn(...)}. Main thread only.
         *
         * @return the live hologram
         * @throws HologramUnavailableException if the type is not available
         */
        public Hologram spawn() {
            return ClaudeLib.api().holograms().spawn(build());
        }
    }
}
