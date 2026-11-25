package dev.claudelib.api.particle;

import java.util.random.RandomGenerator;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Location;
import org.bukkit.World;

/**
 * One frame of a running {@link ParticleAnimation}, handed to a {@link FrameRenderer}. Coordinates passed
 * to {@code spawn} / {@code draw} are <b>relative to the origin</b> (the target location or followed entity).
 *
 * <p><b>Threading:</b> with {@link ParticleBackend#PACKET} renderers run <b>off the main thread</b>. Only
 * use the frame, your own immutable data and {@link Shape}s inside a renderer; never touch the Bukkit
 * world, entities or inventories there. {@link #sound} is safe: it is delivered on the main thread.
 *
 * <pre>{@code
 * FrameRenderer spin = f -> f.draw(ParticleEffect.dust(Color.RED, 1f),
 *         Shape.circle(1.5 - f.progress(), 30).rotateY(f.tick() * 10), 0, 1, 0);
 * }</pre>
 */
public interface ParticleFrame {

    /** @return ticks since the animation started (for looping animations: since the current loop started) */
    int tick();

    /** @return ticks since the current stage started */
    int stageTick();

    /** @return progress of the current stage, 0 on its first tick .. 1 on its last; 0 if it never ends */
    double progress();

    /** @return progress of the whole animation 0..1; 0 if it never ends */
    double totalProgress();

    /** @return origin X */
    double x();

    /** @return origin Y */
    double y();

    /** @return origin Z */
    double z();

    /** @return origin yaw (the followed entity's facing) */
    float yaw();

    /** @return origin pitch */
    float pitch();

    /** @return origin world */
    World world();

    /** @return a new location at the origin */
    Location origin();

    /** @return number of players this frame is sent to */
    int viewers();

    /** @return fast thread-local random */
    RandomGenerator random();

    /**
     * One effect at the origin.
     *
     * <pre>{@code f.spawn(ParticleEffect.of(Particle.EXPLOSION)); }</pre>
     *
     * @param effect effect
     * @return this frame
     */
    ParticleFrame spawn(ParticleEffect effect);

    /**
     * One effect at an offset from the origin.
     *
     * <pre>{@code f.spawn(ParticleEffect.of(Particle.FLAME), 0, 2, 0); }</pre>
     *
     * @param effect effect
     * @param dx     X offset
     * @param dy     Y offset
     * @param dz     Z offset
     * @return this frame
     */
    ParticleFrame spawn(ParticleEffect effect, double dx, double dy, double dz);

    /**
     * The effect at every point of a shape.
     *
     * <pre>{@code f.draw(ParticleEffect.dust(Color.AQUA, 1f), Shape.circle(1, 24)); }</pre>
     *
     * @param effect effect
     * @param shape  shape relative to the origin
     * @return this frame
     */
    ParticleFrame draw(ParticleEffect effect, Shape shape);

    /**
     * The effect at every point of a shape moved by an offset.
     *
     * <pre>{@code f.draw(effect, ring, 0, 1.2, 0); }</pre>
     *
     * @param effect effect
     * @param shape  shape
     * @param dx     X offset
     * @param dy     Y offset
     * @param dz     Z offset
     * @return this frame
     */
    ParticleFrame draw(ParticleEffect effect, Shape shape, double dx, double dy, double dz);

    /**
     * Part of a shape in drawing order without copying it; {@code draw(e, s, 0, f.progress())} grows it.
     *
     * <pre>{@code f.draw(ParticleEffect.of(Particle.ELECTRIC_SPARK), bolt, 0, f.progress()); }</pre>
     *
     * @param effect effect
     * @param shape  shape
     * @param from   start fraction 0..1
     * @param to     end fraction 0..1
     * @return this frame
     */
    ParticleFrame draw(ParticleEffect effect, Shape shape, double from, double to);

    /**
     * Plays a sound at the origin to everyone who sees this frame (delivered on the main thread).
     *
     * <pre>{@code f.sound(Sound.sound(Key.key("entity.lightning_bolt.thunder"), Sound.Source.MASTER, 1f, 1f)); }</pre>
     *
     * @param sound sound
     * @return this frame
     */
    ParticleFrame sound(Sound sound);
}
