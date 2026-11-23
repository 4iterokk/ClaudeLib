package dev.claudelib.api.hologram;

import java.util.List;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * A live (spawned) hologram. All methods must be called on the main thread.
 *
 * <pre>{@code
 * Hologram holo = Hologram.builder(this, "kills")
 *         .type(HologramType.ARMOR_STAND)
 *         .location(loc)
 *         .lines("<red>Top killers", "<gray>loading...")
 *         .spawn();
 *
 * holo.setLine(1, "<gray>1. " + topKiller);   // updates in place
 * holo.hide(player);                           // per-player visibility
 * holo.delete();                               // or holograms().remove(this, "kills")
 * }</pre>
 */
public interface Hologram {

    /**
     * Starts a builder. Default type is {@link HologramType#DISPLAY}.
     *
     * <pre>{@code Hologram holo = Hologram.builder(this, "hi").location(loc).line("Hi").spawn(); }</pre>
     *
     * @param owner owning plugin
     * @param id    id, {@code [a-z0-9_-]+}, unique per owner
     * @return builder
     */
    static HologramDefinition.Builder builder(Plugin owner, String id) {
        return new HologramDefinition.Builder(owner, id);
    }

    /** @return id, unique per owner */
    String id();

    /** @return owning plugin */
    Plugin owner();

    /** @return backend */
    HologramType type();

    /** @return settings */
    HologramSettings settings();

    /** @return copy of the top line location */
    Location location();

    /** @return current lines, top to bottom (unmodifiable copy) */
    List<HologramLine> lines();

    /**
     * Replaces all lines.
     *
     * <pre>{@code holo.setLines(List.of(HologramLine.text("<gold>A"), HologramLine.text("<gray>B"))); }</pre>
     *
     * @param lines new lines
     */
    void setLines(List<HologramLine> lines);

    /**
     * Replaces one line.
     *
     * <pre>{@code holo.setLine(0, HologramLine.item(new ItemStack(Material.DIAMOND))); }</pre>
     *
     * @param index line index
     * @param line  new line
     * @throws IndexOutOfBoundsException if the index is invalid
     */
    void setLine(int index, HologramLine line);

    /**
     * Replaces one line with text.
     *
     * <pre>{@code holo.setLine(1, "<gray>Players: " + count); }</pre>
     *
     * @param index line index
     * @param text  new text
     */
    default void setLine(int index, String text) {
        setLine(index, HologramLine.text(text));
    }

    /**
     * Appends a line at the bottom.
     *
     * <pre>{@code holo.addLine(HologramLine.text("<gray>new bottom line")); }</pre>
     *
     * @param line line
     */
    void addLine(HologramLine line);

    /**
     * Removes a line.
     *
     * <pre>{@code holo.removeLine(holo.lines().size() - 1); }</pre>
     *
     * @param index line index
     */
    void removeLine(int index);

    /**
     * Moves the hologram (top line) to a new location, possibly in another world.
     *
     * <pre>{@code holo.teleport(player.getLocation().add(0, 2.5, 0)); }</pre>
     *
     * @param location new location
     */
    void teleport(Location location);

    /**
     * Re-resolves placeholders of all text lines now (automatic with {@code updateInterval}).
     *
     * <pre>{@code holo.refresh(); }</pre>
     */
    void refresh();

    /**
     * Makes the hologram visible to a player (overrides {@code visibleByDefault(false)}).
     *
     * <pre>{@code holo.show(player); }</pre>
     *
     * @param player player
     */
    void show(Player player);

    /**
     * Hides the hologram from a player.
     *
     * <pre>{@code holo.hide(player); }</pre>
     *
     * @param player player
     */
    void hide(Player player);

    /**
     * Whether the player is allowed to see it (ignores distance).
     *
     * <pre>{@code if (!holo.canSee(player)) holo.show(player); }</pre>
     *
     * @param player player
     * @return visibility
     */
    boolean canSee(Player player);

    /** @return false after {@link #delete()} or when its owner was disabled */
    boolean isSpawned();

    /**
     * Removes the hologram and unregisters it. Further calls on this handle do nothing.
     *
     * <pre>{@code holo.delete(); }</pre>
     */
    void delete();
}
