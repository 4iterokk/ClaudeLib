package dev.claudelib.api.hologram;

/**
 * How a hologram is rendered. Chosen per hologram with {@code Hologram.builder(...).type(...)}.
 *
 * <pre>{@code
 * Hologram.builder(this, "spawn").type(HologramType.PACKET).location(loc).line("<gold>Spawn").spawn();
 * }</pre>
 *
 * <table>
 *   <caption>Backends</caption>
 *   <tr><th>Type</th><th>Entities</th><th>Text</th><th>Needs</th></tr>
 *   <tr><td>{@link #ARMOR_STAND}</td><td>real invisible armor stands (+ item entities)</td><td>same for everyone</td><td>-</td></tr>
 *   <tr><td>{@link #DISPLAY}</td><td>real {@code TextDisplay} / {@code ItemDisplay}</td><td>same for everyone</td><td>-</td></tr>
 *   <tr><td>{@link #PACKET}</td><td>none on the server, client-side display entities</td><td>per viewer ({@code {player}}, PAPI)</td><td>packetevents plugin</td></tr>
 * </table>
 */
public enum HologramType {
    /** Legacy: invisible marker armor stands with custom names; item lines are floating item entities. */
    ARMOR_STAND,
    /** Real display entities: billboard, background, shadow, scale, alignment. */
    DISPLAY,
    /**
     * Client-side display entities sent with packetevents. Nothing exists on the server and text is
     * rendered per viewer. Requires the {@code packetevents} plugin; check
     * {@link HologramService#isAvailable(HologramType)}.
     */
    PACKET
}
