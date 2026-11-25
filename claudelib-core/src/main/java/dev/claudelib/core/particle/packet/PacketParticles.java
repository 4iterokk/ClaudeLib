package dev.claudelib.core.particle.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.protocol.ConnectionState;
import com.github.retrooper.packetevents.protocol.particle.Particle;
import com.github.retrooper.packetevents.protocol.particle.data.ParticleBlockStateData;
import com.github.retrooper.packetevents.protocol.particle.data.ParticleColorData;
import com.github.retrooper.packetevents.protocol.particle.data.ParticleData;
import com.github.retrooper.packetevents.protocol.particle.data.ParticleDustColorTransitionData;
import com.github.retrooper.packetevents.protocol.particle.data.ParticleDustData;
import com.github.retrooper.packetevents.protocol.particle.data.ParticleItemStackData;
import com.github.retrooper.packetevents.protocol.particle.data.ParticleSculkChargeData;
import com.github.retrooper.packetevents.protocol.particle.data.ParticleShriekData;
import com.github.retrooper.packetevents.protocol.particle.data.ParticleTrailData;
import com.github.retrooper.packetevents.protocol.particle.type.ParticleType;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerParticle;
import dev.claudelib.api.particle.ParticleEffect;
import dev.claudelib.core.particle.ParticleSink;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Everything that touches packetevents for particles. Only instantiated when the packetevents plugin is
 * present. Thread-safe: frames are sent from an async thread.
 */
public final class PacketParticles {

    private static final int CACHE_LIMIT = 1024;

    private final Map<org.bukkit.Particle, Optional<ParticleType<?>>> types = new ConcurrentHashMap<>();
    private final Map<ParticleEffect, Optional<Particle<?>>> particles = new ConcurrentHashMap<>();

    /** Whether packets can be sent right now. */
    public boolean ready() {
        PacketEventsAPI<?> api = PacketEvents.getAPI();
        return api != null && api.isInitialized();
    }

    /** The player's packetevents user if it is in the PLAY state, else null (main thread). */
    public Object user(Player player) {
        if (!ready()) {
            return null;
        }
        User user = PacketEvents.getAPI().getPlayerManager().getUser(player);
        return user != null && user.getEncoderState() == ConnectionState.PLAY ? user : null;
    }

    /** A sink that writes packets without flushing and flushes each viewer once at the end. */
    public ParticleSink sink(List<ParticleSink.Viewer> viewers) {
        return new Sink(viewers);
    }

    private Optional<Particle<?>> convert(ParticleEffect effect) {
        Optional<Particle<?>> cached = particles.get(effect);
        if (cached != null) {
            return cached;
        }
        if (particles.size() > CACHE_LIMIT) {
            particles.clear();
        }
        Optional<Particle<?>> out = build(effect);
        particles.put(effect, out);
        return out;
    }

    private Optional<Particle<?>> build(ParticleEffect effect) {
        Optional<ParticleType<?>> type = types.computeIfAbsent(effect.particle(),
                p -> Optional.ofNullable(SpigotConversionUtil.fromBukkitParticle(p)));
        if (type.isEmpty()) {
            return Optional.empty();
        }
        Object d = effect.data();
        if (d == null) {
            return Optional.of(particle(type.get(), null));
        }
        ParticleData data;
        if (d instanceof org.bukkit.Particle.DustTransition t) {
            data = new ParticleDustColorTransitionData(t.getSize(), color(t.getColor()), color(t.getToColor()));
        } else if (d instanceof org.bukkit.Particle.DustOptions o) {
            data = new ParticleDustData(o.getSize(), color(o.getColor()));
        } else if (d instanceof BlockData b) {
            data = new ParticleBlockStateData(SpigotConversionUtil.fromBukkitBlockData(b));
        } else if (d instanceof ItemStack i) {
            data = new ParticleItemStackData(SpigotConversionUtil.fromBukkitItemStack(i));
        } else if (d instanceof Color c) {
            data = new ParticleColorData(c.asARGB());
        } else if (d instanceof Float f) {
            data = new ParticleSculkChargeData(f);
        } else if (d instanceof Integer i) {
            data = new ParticleShriekData(i);
        } else if (d instanceof org.bukkit.Particle.Trail t) {
            Location target = t.getTarget();
            data = new ParticleTrailData(new Vector3d(target.getX(), target.getY(), target.getZ()), color(t.getColor()),
                    t.getDuration());
        } else {
            return Optional.empty(); // e.g. vibration: sent through the Bukkit API instead
        }
        return Optional.of(particle(type.get(), data));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Particle<?> particle(ParticleType<?> type, ParticleData data) {
        return data == null ? new Particle(type) : new Particle(type, data);
    }

    private static com.github.retrooper.packetevents.protocol.color.Color color(Color c) {
        return new com.github.retrooper.packetevents.protocol.color.Color(c.getRed(), c.getGreen(), c.getBlue());
    }

    private final class Sink implements ParticleSink {
        private final List<Viewer> viewers;
        private boolean dirty;

        Sink(List<Viewer> viewers) {
            this.viewers = viewers;
        }

        @Override
        public void emit(ParticleEffect effect, double x, double y, double z) {
            Optional<Particle<?>> particle = convert(effect);
            if (particle.isEmpty()) {
                for (Viewer v : viewers) {
                    ParticleSink.spawn(v.player(), effect, x, y, z);
                }
                return;
            }
            Vector3d pos = new Vector3d(x, y, z);
            Vector3f offset = new Vector3f((float) effect.offsetX(), (float) effect.offsetY(), (float) effect.offsetZ());
            float speed = (float) effect.speed();
            for (Viewer v : viewers) {
                if (v.handle() instanceof User user) {
                    try {
                        // A wrapper is encoded on write, so every viewer gets its own (cheap) instance.
                        user.writePacketSilently(new WrapperPlayServerParticle(particle.get(), effect.force(), pos,
                                offset, speed, effect.count()));
                        dirty = true;
                    } catch (RuntimeException ignored) {
                        // viewer disconnected mid-frame; the next viewer refresh drops them
                    }
                } else {
                    ParticleSink.spawn(v.player(), effect, x, y, z);
                }
            }
        }

        @Override
        public void flush() {
            if (!dirty) {
                return;
            }
            dirty = false;
            for (Viewer v : viewers) {
                if (v.handle() instanceof User user) {
                    try {
                        user.flushPackets();
                    } catch (RuntimeException ignored) {
                        // viewer disconnected
                    }
                }
            }
        }
    }
}
