package dev.claudelib.api.particle;

import java.util.Objects;
import org.bukkit.Location;
import org.bukkit.entity.Entity;

/**
 * Where an animation plays: a fixed location, or an entity it follows (the animation stops when the
 * entity is removed, dies or logs out).
 *
 * <pre>{@code
 * particles.play(this, anim, ParticleTarget.at(player.getLocation()));     // stays where the player was
 * particles.play(this, anim, ParticleTarget.follow(player));               // moves with the player
 * particles.play(this, anim, ParticleTarget.follow(boss, 0, 3, 0));        // 3 blocks above the boss
 * }</pre>
 */
public sealed interface ParticleTarget {

    /**
     * A fixed location (copied).
     *
     * <pre>{@code ParticleTarget.at(block.getLocation().add(0.5, 1, 0.5)) }</pre>
     *
     * @param location location with a world
     * @return target
     */
    static ParticleTarget at(Location location) {
        return new At(location);
    }

    /**
     * Follows an entity's feet.
     *
     * <pre>{@code ParticleTarget.follow(player) }</pre>
     *
     * @param entity entity
     * @return target
     */
    static ParticleTarget follow(Entity entity) {
        return new Follow(entity, 0, 0, 0);
    }

    /**
     * Follows an entity with an offset.
     *
     * <pre>{@code ParticleTarget.follow(player, 0, 2.2, 0) }</pre>
     *
     * @param entity entity
     * @param dx     X offset
     * @param dy     Y offset
     * @param dz     Z offset
     * @return target
     */
    static ParticleTarget follow(Entity entity, double dx, double dy, double dz) {
        return new Follow(entity, dx, dy, dz);
    }

    /**
     * Fixed location.
     *
     * <pre>{@code new ParticleTarget.At(loc) }</pre>
     *
     * @param location location (copied)
     */
    record At(Location location) implements ParticleTarget {
        /**
         * Copies the location.
         *
         * <pre>{@code new ParticleTarget.At(loc) }</pre>
         */
        public At {
            Objects.requireNonNull(location, "location");
            Objects.requireNonNull(location.getWorld(), "location world");
            location = location.clone();
        }

        @Override
        public Location location() {
            return location.clone();
        }
    }

    /**
     * Follows an entity.
     *
     * <pre>{@code new ParticleTarget.Follow(player, 0, 1, 0) }</pre>
     *
     * @param entity entity
     * @param dx     X offset
     * @param dy     Y offset
     * @param dz     Z offset
     */
    record Follow(Entity entity, double dx, double dy, double dz) implements ParticleTarget {
        /**
         * Validates the entity.
         *
         * <pre>{@code new ParticleTarget.Follow(player, 0, 0, 0) }</pre>
         */
        public Follow {
            Objects.requireNonNull(entity, "entity");
        }
    }
}
