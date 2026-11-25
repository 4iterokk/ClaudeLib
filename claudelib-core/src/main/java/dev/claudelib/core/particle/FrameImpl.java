package dev.claudelib.core.particle;

import dev.claudelib.api.particle.ParticleEffect;
import dev.claudelib.api.particle.ParticleFrame;
import dev.claudelib.api.particle.Shape;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Location;
import org.bukkit.World;

/** Reusable frame of one running animation; only used by the thread rendering it. */
final class FrameImpl implements ParticleFrame {

    /** Hard cap per frame so a runaway renderer cannot flood clients. */
    static final int MAX_PER_FRAME = 5000;

    private int tick;
    private int stageTick;
    private double progress;
    private double totalProgress;
    private Origin origin;
    private int viewers;
    private ParticleSink sink;
    private int emitted;
    private final List<Sound> sounds = new ArrayList<>(2);

    /** Origin snapshot taken on the main thread. */
    record Origin(World world, double x, double y, double z, float yaw, float pitch) {
        static Origin of(Location l) {
            return new Origin(l.getWorld(), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch());
        }
    }

    void begin(int tick, double totalProgress, Origin origin, int viewers, ParticleSink sink) {
        this.tick = tick;
        this.totalProgress = totalProgress;
        this.origin = origin;
        this.viewers = viewers;
        this.sink = sink;
        this.emitted = 0;
        this.sounds.clear();
    }

    void stage(int stageTick, double progress) {
        this.stageTick = stageTick;
        this.progress = progress;
    }

    /** Whether the frame hit {@link #MAX_PER_FRAME}. */
    boolean capped() {
        return emitted >= MAX_PER_FRAME;
    }

    List<Sound> sounds() {
        return sounds;
    }

    void end() {
        sink = null;
    }

    private void emit(ParticleEffect effect, double x, double y, double z) {
        if (emitted >= MAX_PER_FRAME) {
            return;
        }
        emitted++;
        sink.emit(effect, x, y, z);
    }

    @Override
    public int tick() {
        return tick;
    }

    @Override
    public int stageTick() {
        return stageTick;
    }

    @Override
    public double progress() {
        return progress;
    }

    @Override
    public double totalProgress() {
        return totalProgress;
    }

    @Override
    public double x() {
        return origin.x();
    }

    @Override
    public double y() {
        return origin.y();
    }

    @Override
    public double z() {
        return origin.z();
    }

    @Override
    public float yaw() {
        return origin.yaw();
    }

    @Override
    public float pitch() {
        return origin.pitch();
    }

    @Override
    public World world() {
        return origin.world();
    }

    @Override
    public Location origin() {
        return new Location(origin.world(), origin.x(), origin.y(), origin.z(), origin.yaw(), origin.pitch());
    }

    @Override
    public int viewers() {
        return viewers;
    }

    @Override
    public RandomGenerator random() {
        return ThreadLocalRandom.current();
    }

    @Override
    public ParticleFrame spawn(ParticleEffect effect) {
        emit(effect, origin.x(), origin.y(), origin.z());
        return this;
    }

    @Override
    public ParticleFrame spawn(ParticleEffect effect, double dx, double dy, double dz) {
        emit(effect, origin.x() + dx, origin.y() + dy, origin.z() + dz);
        return this;
    }

    @Override
    public ParticleFrame draw(ParticleEffect effect, Shape shape) {
        return draw(effect, shape, 0, 0, 0);
    }

    @Override
    public ParticleFrame draw(ParticleEffect effect, Shape shape, double dx, double dy, double dz) {
        double ox = origin.x() + dx;
        double oy = origin.y() + dy;
        double oz = origin.z() + dz;
        for (int i = 0, n = shape.size(); i < n; i++) {
            emit(effect, ox + shape.x(i), oy + shape.y(i), oz + shape.z(i));
        }
        return this;
    }

    @Override
    public ParticleFrame draw(ParticleEffect effect, Shape shape, double from, double to) {
        int n = shape.size();
        int a = (int) Math.floor(Math.max(0, Math.min(1, from)) * n);
        int b = (int) Math.ceil(Math.max(0, Math.min(1, to)) * n);
        for (int i = a; i < b; i++) {
            emit(effect, origin.x() + shape.x(i), origin.y() + shape.y(i), origin.z() + shape.z(i));
        }
        return this;
    }

    @Override
    public ParticleFrame sound(Sound sound) {
        sounds.add(sound);
        return this;
    }
}
