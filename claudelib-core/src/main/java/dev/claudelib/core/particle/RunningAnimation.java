package dev.claudelib.core.particle;

import dev.claudelib.api.particle.ParticleAnimation;
import dev.claudelib.api.particle.ParticleBackend;
import dev.claudelib.api.particle.ParticleTarget;
import dev.claudelib.api.particle.ParticleTask;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * A playing animation. The origin and viewer snapshots are written on the main thread; {@link #elapsed}
 * and the frame belong to the rendering thread (main for BUKKIT, the async ticker for PACKET).
 */
final class RunningAnimation implements ParticleTask {

    private final ParticleServiceImpl service;
    final Plugin owner;
    final ParticleAnimation animation;
    final ParticleTarget target;
    /** Explicit viewers, or null for "everyone nearby". */
    final List<Player> only;
    final ParticleBackend backend;
    final FrameImpl frame = new FrameImpl();

    volatile FrameImpl.Origin origin;
    volatile List<ParticleSink.Viewer> viewers = List.of();
    volatile int elapsed;
    volatile boolean cancelled;
    /** Set by the render thread when the last frame was drawn. */
    volatile boolean ended;
    private volatile boolean done;
    /** Main thread only. */
    int mainTicks;
    private final List<Consumer<ParticleTask>> callbacks = new ArrayList<>(1);

    RunningAnimation(ParticleServiceImpl service, Plugin owner, ParticleAnimation animation, ParticleTarget target,
                     List<Player> only, ParticleBackend backend) {
        this.service = service;
        this.owner = owner;
        this.animation = animation;
        this.target = target;
        this.only = only;
        this.backend = backend;
    }

    @Override
    public Plugin owner() {
        return owner;
    }

    @Override
    public ParticleAnimation animation() {
        return animation;
    }

    @Override
    public ParticleBackend backend() {
        return backend;
    }

    @Override
    public int elapsed() {
        return elapsed;
    }

    @Override
    public boolean isRunning() {
        return !done && !cancelled && !ended;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void cancel() {
        if (!done && !ended) {
            cancelled = true;
        }
    }

    boolean done() {
        return done;
    }

    @Override
    public ParticleTask whenDone(Consumer<ParticleTask> callback) {
        synchronized (callbacks) {
            if (!done) {
                callbacks.add(callback);
                return this;
            }
        }
        service.callback(this, callback);
        return this;
    }

    /** Marks it finished and returns the callbacks to run (main thread). */
    List<Consumer<ParticleTask>> finish() {
        synchronized (callbacks) {
            if (done) {
                return List.of();
            }
            done = true;
            List<Consumer<ParticleTask>> out = List.copyOf(callbacks);
            callbacks.clear();
            return out;
        }
    }
}
