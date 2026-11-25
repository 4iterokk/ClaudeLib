package dev.claudelib.core.particle;

import dev.claudelib.api.particle.ParticleEffect;
import java.util.List;
import org.bukkit.entity.Player;

/** Receives the particles of one frame (or one-shot) and delivers them to a fixed viewer list. */
public interface ParticleSink {

    /** A receiver; {@code handle} is the packetevents user for the packet backend, else null. */
    record Viewer(Player player, Object handle) {
    }

    /** Sends one effect at absolute world coordinates. */
    void emit(ParticleEffect effect, double x, double y, double z);

    /** Ends the frame (flushes batched packets). */
    void flush();

    /** Bukkit backend: {@code Player#spawnParticle} per viewer. */
    static ParticleSink bukkit(List<Viewer> viewers) {
        return new ParticleSink() {
            @Override
            public void emit(ParticleEffect effect, double x, double y, double z) {
                for (Viewer v : viewers) {
                    spawn(v.player(), effect, x, y, z);
                }
            }

            @Override
            public void flush() {
            }
        };
    }

    /** Sends one effect to one player through the Bukkit API. */
    static void spawn(Player player, ParticleEffect e, double x, double y, double z) {
        player.spawnParticle(e.particle(), x, y, z, e.count(), e.offsetX(), e.offsetY(), e.offsetZ(), e.speed(),
                e.data(), e.force());
    }
}
