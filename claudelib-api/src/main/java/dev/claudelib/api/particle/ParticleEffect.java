package dev.claudelib.api.particle;

import java.util.Objects;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.data.BlockData;
import org.bukkit.inventory.ItemStack;

/**
 * Immutable description of one particle "puff": type, count, random offset, speed and data. Every
 * {@code with}-style method returns a copy, so effects can be kept in constants.
 *
 * <pre>{@code
 * ParticleEffect red = ParticleEffect.dust(Color.RED, 1.5f);                 // coloured dust
 * ParticleEffect flame = ParticleEffect.of(Particle.FLAME).count(5).spread(0.2).speed(0.01);
 * ParticleEffect stone = ParticleEffect.block(Particle.BLOCK, Material.STONE).count(10);
 * ParticleEffect up = ParticleEffect.of(Particle.END_ROD).directional(0, 1, 0, 0.2);  // flies upwards
 * ClaudeLib.api().particles().spawn(red, player.getLocation().add(0, 2, 0));
 * }</pre>
 *
 * @param particle Bukkit particle type
 * @param count    amount; {@code 0} makes the offset a direction (see {@link #directional})
 * @param offsetX  random spread on X (or direction X when count is 0)
 * @param offsetY  random spread on Y
 * @param offsetZ  random spread on Z
 * @param speed    "extra" value: speed for most particles
 * @param data     particle data, required when {@link Particle#getDataType()} is not {@code Void}
 *                 ({@code DustOptions}, {@code DustTransition}, {@code BlockData}, {@code ItemStack}, {@code Color}, ...)
 * @param force    long distance: visible up to 512 blocks and even with "minimal" particle settings
 */
public record ParticleEffect(Particle particle, int count, double offsetX, double offsetY, double offsetZ,
                             double speed, Object data, boolean force) {

    /**
     * Validates the data type.
     *
     * <pre>{@code new ParticleEffect(Particle.FLAME, 1, 0, 0, 0, 0, null, false); }</pre>
     *
     * @throws IllegalArgumentException if data is missing or of the wrong type
     */
    public ParticleEffect {
        Objects.requireNonNull(particle, "particle");
        if (count < 0) {
            throw new IllegalArgumentException("count must be >= 0");
        }
        Class<?> type = particle.getDataType();
        if (type == Void.class) {
            if (data != null) {
                throw new IllegalArgumentException(particle + " takes no data, got " + data.getClass().getSimpleName());
            }
        } else if (data == null) {
            throw new IllegalArgumentException(particle + " needs data of type " + type.getSimpleName());
        } else if (!type.isInstance(data)) {
            throw new IllegalArgumentException(particle + " needs " + type.getSimpleName() + ", got "
                    + data.getClass().getSimpleName());
        }
    }

    /**
     * A particle without data, count 1, no offset, no speed.
     *
     * <pre>{@code ParticleEffect flame = ParticleEffect.of(Particle.FLAME); }</pre>
     *
     * @param particle type (must not need data)
     * @return effect
     */
    public static ParticleEffect of(Particle particle) {
        return new ParticleEffect(particle, 1, 0, 0, 0, 0, null, false);
    }

    /**
     * A particle with data.
     *
     * <pre>{@code ParticleEffect e = ParticleEffect.of(Particle.ENTITY_EFFECT, Color.AQUA); }</pre>
     *
     * @param particle type
     * @param data     data of {@link Particle#getDataType()}
     * @return effect
     */
    public static ParticleEffect of(Particle particle, Object data) {
        return new ParticleEffect(particle, 1, 0, 0, 0, 0, data, false);
    }

    /**
     * Coloured redstone dust.
     *
     * <pre>{@code ParticleEffect red = ParticleEffect.dust(Color.RED, 1.2f); }</pre>
     *
     * @param color colour
     * @param size  size, 0.01..4 (1 = vanilla redstone)
     * @return effect
     */
    public static ParticleEffect dust(Color color, float size) {
        return of(Particle.DUST, new Particle.DustOptions(color, size));
    }

    /**
     * Coloured dust from an RGB int.
     *
     * <pre>{@code ParticleEffect gold = ParticleEffect.dust(0xFFAA00, 1f); }</pre>
     *
     * @param rgb  {@code 0xRRGGBB}
     * @param size size
     * @return effect
     */
    public static ParticleEffect dust(int rgb, float size) {
        return dust(Color.fromRGB(rgb & 0xFFFFFF), size);
    }

    /**
     * Dust that fades from one colour to another.
     *
     * <pre>{@code ParticleEffect fade = ParticleEffect.dustTransition(Color.RED, Color.BLACK, 1.5f); }</pre>
     *
     * @param from start colour
     * @param to   end colour
     * @param size size
     * @return effect
     */
    public static ParticleEffect dustTransition(Color from, Color to, float size) {
        return of(Particle.DUST_COLOR_TRANSITION, new Particle.DustTransition(from, to, size));
    }

    /**
     * A block particle ({@code BLOCK}, {@code FALLING_DUST}, {@code BLOCK_MARKER}, {@code DUST_PILLAR}, ...).
     *
     * <pre>{@code ParticleEffect debris = ParticleEffect.block(Particle.BLOCK, Material.REDSTONE_BLOCK).count(20).spread(0.4); }</pre>
     *
     * @param particle block particle type
     * @param material block material
     * @return effect
     */
    public static ParticleEffect block(Particle particle, Material material) {
        return of(particle, material.createBlockData());
    }

    /**
     * A block particle from block data.
     *
     * <pre>{@code ParticleEffect e = ParticleEffect.block(Particle.FALLING_DUST, Material.SAND.createBlockData()); }</pre>
     *
     * @param particle block particle type
     * @param data     block data
     * @return effect
     */
    public static ParticleEffect block(Particle particle, BlockData data) {
        return of(particle, data);
    }

    /**
     * Item crack particles.
     *
     * <pre>{@code ParticleEffect e = ParticleEffect.item(new ItemStack(Material.DIAMOND)).count(8).spread(0.3).speed(0.05); }</pre>
     *
     * @param item item
     * @return effect
     */
    public static ParticleEffect item(ItemStack item) {
        return of(Particle.ITEM, item.clone());
    }

    /**
     * Copy with another count.
     *
     * <pre>{@code effect.count(10) }</pre>
     *
     * @param count amount, 0 = directional
     * @return copy
     */
    public ParticleEffect count(int count) {
        return new ParticleEffect(particle, count, offsetX, offsetY, offsetZ, speed, data, force);
    }

    /**
     * Copy with another random spread per axis.
     *
     * <pre>{@code effect.offset(0.5, 0.1, 0.5) }</pre>
     *
     * @param x spread X
     * @param y spread Y
     * @param z spread Z
     * @return copy
     */
    public ParticleEffect offset(double x, double y, double z) {
        return new ParticleEffect(particle, count, x, y, z, speed, data, force);
    }

    /**
     * Copy with the same random spread on all axes.
     *
     * <pre>{@code effect.spread(0.3) }</pre>
     *
     * @param r spread
     * @return copy
     */
    public ParticleEffect spread(double r) {
        return offset(r, r, r);
    }

    /**
     * Copy with another speed ("extra").
     *
     * <pre>{@code effect.speed(0.05) }</pre>
     *
     * @param speed speed
     * @return copy
     */
    public ParticleEffect speed(double speed) {
        return new ParticleEffect(particle, count, offsetX, offsetY, offsetZ, speed, data, force);
    }

    /**
     * Copy that flies in a direction: count 0, offset = direction, speed = multiplier.
     * Works for motion particles (FLAME, END_ROD, CLOUD, ...), not for dust.
     *
     * <pre>{@code ParticleEffect.of(Particle.FLAME).directional(0, 1, 0, 0.1) }</pre>
     *
     * @param dx    direction X
     * @param dy    direction Y
     * @param dz    direction Z
     * @param speed multiplier
     * @return copy
     */
    public ParticleEffect directional(double dx, double dy, double dz, double speed) {
        return new ParticleEffect(particle, 0, dx, dy, dz, speed, data, force);
    }

    /**
     * Copy with other data.
     *
     * <pre>{@code ParticleEffect.of(Particle.DUST, new Particle.DustOptions(Color.RED, 1)).data(new Particle.DustOptions(Color.BLUE, 1)) }</pre>
     *
     * @param data data of {@link Particle#getDataType()}
     * @return copy
     */
    public ParticleEffect data(Object data) {
        return new ParticleEffect(particle, count, offsetX, offsetY, offsetZ, speed, data, force);
    }

    /**
     * Copy with long-distance rendering on or off.
     *
     * <pre>{@code effect.force(true) }</pre>
     *
     * @param force long distance
     * @return copy
     */
    public ParticleEffect force(boolean force) {
        return new ParticleEffect(particle, count, offsetX, offsetY, offsetZ, speed, data, force);
    }
}
