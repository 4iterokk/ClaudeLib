package dev.claudelib.api.hologram;

/**
 * Thrown by {@link HologramService#spawn(HologramDefinition)} when the requested
 * {@link HologramType} cannot be used, i.e. {@link HologramType#PACKET} without the packetevents plugin.
 *
 * <pre>{@code
 * HologramType type = holograms.isAvailable(HologramType.PACKET) ? HologramType.PACKET : HologramType.DISPLAY;
 * }</pre>
 */
public final class HologramUnavailableException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param message message
     */
    public HologramUnavailableException(String message) {
        super(message);
    }
}
