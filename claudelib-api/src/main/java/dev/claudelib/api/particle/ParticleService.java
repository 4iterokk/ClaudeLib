package dev.claudelib.api.particle;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Plays particle animations and one-shot effects. Obtain it with {@code ClaudeLib.api().particles()}.
 * Call it on the main thread. A plugin's running animations and named animations are removed when it
 * disables.
 *
 * <pre>{@code
 * ParticleService particles = ClaudeLib.api().particles();
 *
 * // one-shot
 * particles.draw(ParticleEffect.dust(Color.AQUA, 1f), Shape.circle(1, 30), player.getLocation());
 *
 * // animation; PACKET (packetevents) runs frames off the main thread when available
 * particles.play(this, ParticlePresets.ban(), target.getLocation())
 *         .whenDone(t -> target.kick(Component.text("Banned")));
 *
 * // named animations, usable from YAML: "[particle_animation] myplugin:ring"
 * particles.register(this, "ring", ring);
 * }</pre>
 */
public interface ParticleService {

    /**
     * Plays an animation for every player near the target.
     *
     * <pre>{@code ParticleTask t = particles.play(this, ParticlePresets.freeze(), ParticleTarget.follow(player)); }</pre>
     *
     * @param owner     owning plugin
     * @param animation animation
     * @param target    where
     * @return running task
     */
    ParticleTask play(Plugin owner, ParticleAnimation animation, ParticleTarget target);

    /**
     * Plays an animation that only the given players see (when near the target).
     *
     * <pre>{@code particles.play(this, ParticlePresets.celebrate(), ParticleTarget.follow(player), List.of(player)); }</pre>
     *
     * @param owner     owning plugin
     * @param animation animation
     * @param target    where
     * @param viewers   the only players who see it
     * @return running task
     */
    ParticleTask play(Plugin owner, ParticleAnimation animation, ParticleTarget target,
                      Collection<? extends Player> viewers);

    /**
     * Plays an animation at a fixed location.
     *
     * <pre>{@code particles.play(this, ParticlePresets.ban(), target.getLocation()); }</pre>
     *
     * @param owner     owning plugin
     * @param animation animation
     * @param at        location
     * @return running task
     */
    default ParticleTask play(Plugin owner, ParticleAnimation animation, Location at) {
        return play(owner, animation, ParticleTarget.at(at));
    }

    /**
     * Plays an animation that follows an entity.
     *
     * <pre>{@code particles.play(this, ParticlePresets.aura(Color.PURPLE), player); }</pre>
     *
     * @param owner     owning plugin
     * @param animation animation
     * @param entity    entity to follow
     * @return running task
     */
    default ParticleTask play(Plugin owner, ParticleAnimation animation, Entity entity) {
        return play(owner, animation, ParticleTarget.follow(entity));
    }

    /**
     * One effect for players within 32 blocks.
     *
     * <pre>{@code particles.spawn(ParticleEffect.of(Particle.HEART).count(5).spread(0.4), player.getEyeLocation()); }</pre>
     *
     * @param effect effect
     * @param at     location
     */
    void spawn(ParticleEffect effect, Location at);

    /**
     * One effect for the given players only.
     *
     * <pre>{@code particles.spawn(ParticleEffect.of(Particle.HAPPY_VILLAGER), loc, List.of(player)); }</pre>
     *
     * @param effect  effect
     * @param at      location
     * @param viewers receivers
     */
    void spawn(ParticleEffect effect, Location at, Collection<? extends Player> viewers);

    /**
     * A shape for players within 32 blocks.
     *
     * <pre>{@code particles.draw(ParticleEffect.dust(Color.RED, 1f), Shape.sphere(1, 60), loc); }</pre>
     *
     * @param effect effect
     * @param shape  shape relative to {@code at}
     * @param at     origin
     */
    void draw(ParticleEffect effect, Shape shape, Location at);

    /**
     * A shape for the given players only.
     *
     * <pre>{@code particles.draw(effect, Shape.line(a, b, 30), player.getLocation(), List.of(player)); }</pre>
     *
     * @param effect  effect
     * @param shape   shape relative to {@code at}
     * @param at      origin
     * @param viewers receivers
     */
    void draw(ParticleEffect effect, Shape shape, Location at, Collection<? extends Player> viewers);

    /**
     * Registers a named animation as {@code <plugin>:<id>} (for {@link #find} and the
     * {@code [particle_animation]} action). Replaces an existing one of the same owner.
     *
     * <pre>{@code particles.register(this, "ring", ring);   // YAML: "[particle_animation] myplugin:ring" }</pre>
     *
     * @param owner     owning plugin
     * @param id        id, {@code [a-z0-9_-]+}
     * @param animation animation
     */
    void register(Plugin owner, String id, ParticleAnimation animation);

    /**
     * Removes a named animation.
     *
     * <pre>{@code particles.unregister(this, "ring"); }</pre>
     *
     * @param owner owning plugin
     * @param id    id
     * @return whether it existed
     */
    boolean unregister(Plugin owner, String id);

    /**
     * Finds a named animation by {@code plugin:id}, or by bare id when only one plugin has it.
     * Built-ins: {@code claudelib:ban}, {@code kick}, {@code freeze}, {@code celebrate}, {@code teleport}, {@code aura}.
     *
     * <pre>{@code particles.find("claudelib:ban").ifPresent(a -> particles.play(this, a, loc)); }</pre>
     *
     * @param key key
     * @return animation
     */
    Optional<ParticleAnimation> find(String key);

    /** @return all named animation keys, sorted */
    Set<String> keys();

    /**
     * Running animations of a plugin.
     *
     * <pre>{@code particles.running(this).forEach(ParticleTask::cancel); }</pre>
     *
     * @param owner owning plugin
     * @return snapshot
     */
    Collection<ParticleTask> running(Plugin owner);

    /** @return snapshot of all running animations */
    Collection<ParticleTask> running();

    /**
     * Cancels all running animations of a plugin.
     *
     * <pre>{@code particles.cancelAll(this); }</pre>
     *
     * @param owner owning plugin
     */
    void cancelAll(Plugin owner);

    /**
     * Whether a backend can be used. {@link ParticleBackend#PACKET} needs the packetevents plugin.
     *
     * <pre>{@code if (!particles.isAvailable(ParticleBackend.PACKET)) getLogger().info("Install packetevents for async particles"); }</pre>
     *
     * @param backend backend
     * @return availability
     */
    boolean isAvailable(ParticleBackend backend);

    /** @return what {@link ParticleBackend#AUTO} resolves to right now */
    ParticleBackend defaultBackend();
}
