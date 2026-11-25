package dev.claudelib.api.particle;

/**
 * How particles are sent to players. Chosen per animation with {@code ParticleAnimation.builder().backend(...)}.
 *
 * <pre>{@code
 * ParticleAnimation anim = ParticleAnimation.builder().backend(ParticleBackend.PACKET).duration(40).frame(f -> ...).build();
 * }</pre>
 *
 * <table>
 *   <caption>Backends</caption>
 *   <tr><th>Backend</th><th>Thread</th><th>How</th><th>Needs</th></tr>
 *   <tr><td>{@link #BUKKIT}</td><td>main thread</td><td>{@code Player#spawnParticle} per viewer</td><td>-</td></tr>
 *   <tr><td>{@link #PACKET}</td><td>async (off the main thread)</td><td>raw particle packets via packetevents,
 *       batched and flushed once per viewer per frame</td><td>packetevents plugin</td></tr>
 * </table>
 */
public enum ParticleBackend {
    /** {@link #PACKET} when packetevents is installed, otherwise {@link #BUKKIT}. The default. */
    AUTO,
    /** Bukkit API on the main thread. Works everywhere. */
    BUKKIT,
    /**
     * Particle packets sent with packetevents. Frames are computed and sent off the main thread, so
     * animations cost (almost) no server tick time. Falls back to {@link #BUKKIT} with a warning when
     * packetevents is missing; check {@link ParticleService#isAvailable(ParticleBackend)}.
     */
    PACKET
}
