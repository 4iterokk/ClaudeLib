package dev.claudelib.api.hologram;

import java.util.Collection;
import java.util.Optional;
import org.bukkit.plugin.Plugin;

/**
 * Spawns and tracks holograms. Obtain it with {@code ClaudeLib.api().holograms()}. Main thread only.
 * Holograms are not saved: spawn them in {@code onEnable}. A plugin's holograms are removed
 * automatically when it disables.
 *
 * <pre>{@code
 * HologramService holograms = ClaudeLib.api().holograms();
 * HologramType type = holograms.isAvailable(HologramType.PACKET) ? HologramType.PACKET : HologramType.DISPLAY;
 * Hologram holo = holograms.spawn(Hologram.builder(this, "spawn").type(type).location(loc).line("<gold>Spawn").build());
 * holograms.find(this, "spawn").ifPresent(h -> h.setLine(0, "<green>Spawn"));
 * holograms.remove(this, "spawn");
 * }</pre>
 */
public interface HologramService {

    /**
     * Spawns a hologram. An existing hologram with the same owner and id is deleted first.
     *
     * <pre>{@code Hologram holo = holograms.spawn(definition); }</pre>
     *
     * @param definition definition
     * @return live hologram
     * @throws HologramUnavailableException if {@link #isAvailable(HologramType)} is false for its type
     */
    Hologram spawn(HologramDefinition definition);

    /**
     * Finds a live hologram.
     *
     * <pre>{@code holograms.find(this, "spawn").ifPresent(Hologram::refresh); }</pre>
     *
     * @param owner owning plugin
     * @param id    id
     * @return the hologram
     */
    Optional<Hologram> find(Plugin owner, String id);

    /**
     * All live holograms of a plugin.
     *
     * <pre>{@code holograms.all(this).forEach(Hologram::refresh); }</pre>
     *
     * @param owner owning plugin
     * @return unmodifiable snapshot
     */
    Collection<Hologram> all(Plugin owner);

    /**
     * All live holograms of every plugin.
     *
     * <pre>{@code int count = holograms.all().size(); }</pre>
     *
     * @return unmodifiable snapshot
     */
    Collection<Hologram> all();

    /**
     * Deletes a hologram.
     *
     * <pre>{@code holograms.remove(this, "spawn"); }</pre>
     *
     * @param owner owning plugin
     * @param id    id
     * @return whether one existed
     */
    boolean remove(Plugin owner, String id);

    /**
     * Deletes all holograms of a plugin.
     *
     * <pre>{@code holograms.removeAll(this); }</pre>
     *
     * @param owner owning plugin
     */
    void removeAll(Plugin owner);

    /**
     * Whether a backend can be used right now. {@link HologramType#PACKET} needs the packetevents plugin.
     *
     * <pre>{@code if (!holograms.isAvailable(HologramType.PACKET)) getLogger().warning("Install packetevents"); }</pre>
     *
     * @param type backend
     * @return availability
     */
    boolean isAvailable(HologramType type);
}
