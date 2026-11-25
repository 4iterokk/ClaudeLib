package dev.claudelib.api.particle;

import java.util.function.Consumer;
import org.bukkit.plugin.Plugin;

/**
 * A playing animation, returned by {@link ParticleService#play}. Thread-safe.
 *
 * <pre>{@code
 * ParticleTask task = ClaudeLib.api().particles().play(this, ParticlePresets.ban(), ParticleTarget.at(target.getLocation()));
 * task.whenDone(t -> {
 *     if (!t.isCancelled()) {
 *         target.ban("Cheating", (java.util.Date) null, null, true);
 *     }
 * });
 * }</pre>
 */
public interface ParticleTask {

    /** @return owning plugin */
    Plugin owner();

    /** @return the animation */
    ParticleAnimation animation();

    /** @return backend actually used ({@link ParticleBackend#BUKKIT} or {@link ParticleBackend#PACKET}) */
    ParticleBackend backend();

    /** @return ticks played so far */
    int elapsed();

    /** @return whether it is still playing */
    boolean isRunning();

    /** @return whether it was stopped by {@link #cancel()}, its target vanishing, an error or a plugin disable */
    boolean isCancelled();

    /**
     * Stops the animation. Callbacks from {@link #whenDone} run on the next tick.
     *
     * <pre>{@code task.cancel(); }</pre>
     */
    void cancel();

    /**
     * Runs a callback on the main thread when the animation ends or is cancelled (immediately if it
     * already has). Not called when the owning plugin is disabled.
     *
     * <pre>{@code task.whenDone(t -> player.sendMessage("done, cancelled=" + t.isCancelled())); }</pre>
     *
     * @param callback callback
     * @return this task
     */
    ParticleTask whenDone(Consumer<ParticleTask> callback);
}
