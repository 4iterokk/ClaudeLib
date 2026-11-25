package dev.claudelib.api.particle;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.util.Vector;

/**
 * Ready-made animations, all played around a player's feet. Each call builds a new animation (build it
 * once and keep it if you play it often). They are also registered as named animations
 * {@code claudelib:ban}, {@code claudelib:kick}, {@code claudelib:freeze}, {@code claudelib:celebrate},
 * {@code claudelib:teleport} and {@code claudelib:aura} for the {@code [particle_animation]} action.
 *
 * <pre>{@code
 * ParticleService particles = ClaudeLib.api().particles();
 * particles.play(this, ParticlePresets.ban(), target.getLocation())          // 4 s, then ban
 *         .whenDone(t -> target.ban("Cheating", (java.util.Date) null, null, true));
 * particles.play(this, ParticlePresets.aura(Color.PURPLE), player);          // loops until cancelled
 * ParticleAnimation slowBan = ParticlePresets.ban(Color.ORANGE).toBuilder().viewDistance(64).build();
 * }</pre>
 */
public final class ParticlePresets {

    private ParticlePresets() {
    }

    /**
     * Ban: dark spirals close in under a spinning red X, lightning strikes, a shockwave blows out and an
     * iron cage drops over the target. 80 ticks.
     *
     * <pre>{@code particles.play(this, ParticlePresets.ban(), target.getLocation()); }</pre>
     *
     * @return animation
     */
    public static ParticleAnimation ban() {
        return ban(Color.fromRGB(0xE01010));
    }

    /**
     * {@link #ban()} in another colour.
     *
     * <pre>{@code ParticlePresets.ban(Color.PURPLE) }</pre>
     *
     * @param color main colour
     * @return animation
     */
    public static ParticleAnimation ban(Color color) {
        ParticleEffect main = ParticleEffect.dust(color, 1.3f);
        ParticleEffect dark = ParticleEffect.dust(Color.fromRGB(0x1A1A1A), 1.2f);
        ParticleEffect boltCore = ParticleEffect.dust(Color.WHITE, 1.6f).force(true);
        ParticleEffect spark = ParticleEffect.of(Particle.ELECTRIC_SPARK).force(true);
        ParticleEffect smoke = ParticleEffect.of(Particle.LARGE_SMOKE).count(6).spread(0.4).speed(0.02);
        ParticleEffect bars = ParticleEffect.dust(Color.fromRGB(0x6A6A6A), 1.0f);
        ParticleEffect lava = ParticleEffect.of(Particle.LAVA).count(12).spread(0.4);
        ParticleEffect crit = ParticleEffect.of(Particle.CRIT).count(20).spread(0.6).speed(0.2);

        Shape strand = Shape.helix(1, 2.2, 1, 22);
        Shape cross = Shape.cross(0.7, 9);
        Shape bolt = Shape.lightning(12, 9, 0.7, 6, 1337L);
        Shape ring = Shape.circle(1, 48);
        Shape burst = Shape.sphere(1, 70);
        Shape cage = cage(0.85, 2.3, 8);

        return ParticleAnimation.builder()
                .at(0, f -> f.sound(sound("block.beacon.deactivate", 1f, 0.6f)))
                .stage(0, 30, f -> {
                    double r = 2.2 - 1.5 * f.progress();
                    double spin = f.tick() * 12;
                    Shape s = strand.scale(r, 1, r);
                    f.draw(main, s.rotateY(spin));
                    f.draw(dark, s.rotateY(spin + 180));
                    if (f.stageTick() % 6 == 0) {
                        f.spawn(smoke, 0, 0.1, 0);
                    }
                })
                .stage(0, 36, f -> f.draw(main, cross.rotateY(f.tick() * 9), 0, 2.7, 0))
                .at(30, f -> f.sound(sound("entity.lightning_bolt.thunder", 0.9f, 1.2f)))
                .stage(30, 35, f -> {
                    f.draw(spark, bolt, 0, f.progress());
                    f.draw(boltCore, bolt, 0, f.progress());
                })
                .at(35, f -> {
                    f.spawn(ParticleEffect.of(Particle.EXPLOSION), 0, 0.5, 0);
                    f.spawn(lava, 0, 0.3, 0);
                    f.sound(sound("entity.generic.explode", 0.7f, 1.3f));
                })
                .stage(35, 45, f -> f.draw(main, burst.scale(0.4 + 2.2 * f.progress()), 0, 1, 0))
                .stage(35, 55, f -> f.draw(dark, ring.scale(0.5 + 4 * f.progress()), 0, 0.1, 0))
                .stage(40, 48, f -> f.draw(bars, cage, 0, 3 * (1 - f.progress()), 0))
                .at(48, f -> {
                    f.sound(sound("block.anvil.land", 0.6f, 0.8f));
                    f.spawn(crit, 0, 0.2, 0);
                })
                .stage(48, 80, f -> {
                    if (f.stageTick() % 2 == 0) {
                        f.draw(bars, cage);
                    }
                })
                .viewDistance(48)
                .build();
    }

    /**
     * Kick: a knockback puff, expanding orange rings and angry clouds above the head. 30 ticks.
     *
     * <pre>{@code particles.play(this, ParticlePresets.kick(), target.getLocation()); }</pre>
     *
     * @return animation
     */
    public static ParticleAnimation kick() {
        ParticleEffect orange = ParticleEffect.dust(0xFF8C00, 1.2f);
        ParticleEffect yellow = ParticleEffect.dust(0xFFD000, 1f);
        ParticleEffect cloud = ParticleEffect.of(Particle.CLOUD).count(20).spread(0.3).speed(0.08);
        ParticleEffect crit = ParticleEffect.of(Particle.CRIT).count(15).spread(0.4).speed(0.3);
        ParticleEffect angry = ParticleEffect.of(Particle.ANGRY_VILLAGER);
        Shape ring = Shape.circle(1, 36);
        return ParticleAnimation.builder()
                .at(0, f -> {
                    f.sound(sound("entity.player.attack.knockback", 1f, 0.8f));
                    f.spawn(cloud, 0, 1, 0);
                    f.spawn(crit, 0, 1, 0);
                })
                .stage(0, 12, f -> {
                    double r = 0.4 + 2.6 * f.progress();
                    f.draw(orange, ring.scale(r), 0, 0.2, 0);
                    f.draw(yellow, ring.scale(r * 0.8), 0, 1.0, 0);
                })
                .stage(0, 30, f -> {
                    if (f.stageTick() % 6 == 0) {
                        f.spawn(angry, 0, 2.4, 0);
                    }
                })
                .build();
    }

    /**
     * Freeze: an icy spiral grows up the target, an ice cube forms around it and shatters. 50 ticks.
     *
     * <pre>{@code particles.play(this, ParticlePresets.freeze(), ParticleTarget.follow(player)); }</pre>
     *
     * @return animation
     */
    public static ParticleAnimation freeze() {
        ParticleEffect ice = ParticleEffect.dust(0xA8E8FF, 1.1f);
        ParticleEffect white = ParticleEffect.dust(0xFFFFFF, 0.9f);
        ParticleEffect snow = ParticleEffect.of(Particle.SNOWFLAKE).count(2).spread(0.3).speed(0.01);
        ParticleEffect shards = ParticleEffect.block(Particle.BLOCK, Material.ICE).count(30).spread(0.5);
        Shape spiral = Shape.helix(0.9, 2.3, 2.5, 50);
        Shape cube = Shape.cube(1.3, 8);
        return ParticleAnimation.builder()
                .at(0, f -> f.sound(sound("entity.player.hurt_freeze", 1f, 1f)))
                .stage(0, 25, f -> {
                    f.draw(ice, spiral.rotateY(f.tick() * 14), 0, f.progress());
                    if (f.stageTick() % 3 == 0) {
                        f.spawn(snow, 0, 1.2, 0);
                    }
                })
                .at(20, f -> f.sound(sound("block.glass.place", 1f, 1.4f)))
                .stage(20, 50, f -> {
                    if (f.stageTick() % 2 == 0) {
                        f.draw(white, cube, 0, 1.0, 0);
                    }
                })
                .at(49, f -> {
                    f.sound(sound("block.glass.break", 1f, 1.2f));
                    f.spawn(shards, 0, 1, 0);
                })
                .build();
    }

    /**
     * Celebrate: a rainbow double helix, firework bursts and totem sparkles. 40 ticks.
     *
     * <pre>{@code particles.play(this, ParticlePresets.celebrate(), player); }</pre>
     *
     * @return animation
     */
    public static ParticleAnimation celebrate() {
        ParticleEffect firework = ParticleEffect.of(Particle.FIREWORK).count(40).spread(0.1).speed(0.25);
        ParticleEffect totem = ParticleEffect.of(Particle.TOTEM_OF_UNDYING).count(6).spread(0.5).speed(0.3);
        Shape strand = Shape.helix(0.8, 2.4, 2, 40);
        return ParticleAnimation.builder()
                .at(0, f -> f.sound(sound("entity.player.levelup", 1f, 1f)))
                .stage(0, 40, f -> {
                    double grow = Math.min(1, f.progress() * 2);
                    for (int s = 0; s < 2; s++) {
                        Shape part = strand.rotateY(f.tick() * 10 + s * 180).portion(0, grow);
                        for (int i = 0; i < part.size(); i++) {
                            float hue = (float) ((i / (double) strand.size() + f.tick() * 0.02) % 1.0);
                            f.spawn(ParticleEffect.dust(hsv(hue), 1f), part.x(i), part.y(i), part.z(i));
                        }
                    }
                    if (f.stageTick() % 4 == 0) {
                        f.spawn(totem, 0, 1, 0);
                    }
                })
                .at(15, f -> {
                    f.spawn(firework, 0, 2.6, 0);
                    f.sound(sound("entity.firework_rocket.blast", 1f, 1f));
                })
                .at(28, f -> {
                    f.spawn(firework, 0.8, 3, 0.4);
                    f.sound(sound("entity.firework_rocket.twinkle", 1f, 1f));
                })
                .build();
    }

    /**
     * Teleport: purple rings swirl inwards with portal particles, then a burst of light. 30 ticks.
     *
     * <pre>{@code particles.play(this, ParticlePresets.teleport(), player.getLocation()); }</pre>
     *
     * @return animation
     */
    public static ParticleAnimation teleport() {
        ParticleEffect purple = ParticleEffect.dust(0x9B30FF, 1f);
        ParticleEffect portal = ParticleEffect.of(Particle.PORTAL).count(8).spread(0.4).speed(0.6);
        ParticleEffect reverse = ParticleEffect.of(Particle.REVERSE_PORTAL).count(30).spread(0.3).speed(0.1);
        Shape ring = Shape.circle(1, 20);
        Shape burst = Shape.sphere(1, 30);
        List<ParticleEffect> rays = new ArrayList<>();
        for (int i = 0; i < burst.size(); i++) {
            rays.add(ParticleEffect.of(Particle.END_ROD).directional(burst.x(i), burst.y(i), burst.z(i), 0.15));
        }
        return ParticleAnimation.builder()
                .at(0, f -> f.sound(sound("block.portal.ambient", 0.4f, 2f)))
                .stage(0, 30, f -> {
                    double r = 1.4 * (1 - f.progress()) + 0.2;
                    for (int h = 0; h < 3; h++) {
                        f.draw(purple, ring.scale(r).rotateY(f.tick() * 15 + h * 40), 0, h * 0.9, 0);
                    }
                    f.spawn(portal, 0, 1, 0);
                })
                .at(29, f -> {
                    f.sound(sound("entity.enderman.teleport", 1f, 1f));
                    for (int i = 0; i < burst.size(); i++) {
                        f.spawn(rays.get(i), burst.x(i) * 0.3, 1 + burst.y(i) * 0.3, burst.z(i) * 0.3);
                    }
                    f.spawn(reverse, 0, 1, 0);
                })
                .build();
    }

    /**
     * Aura: a rotating ring at the feet and two orbiting sparks. Loops until cancelled; draws every 2 ticks.
     *
     * <pre>{@code ParticleTask aura = particles.play(this, ParticlePresets.aura(Color.AQUA), player); }</pre>
     *
     * @param color colour
     * @return animation
     */
    public static ParticleAnimation aura(Color color) {
        ParticleEffect dust = ParticleEffect.dust(color, 0.9f);
        ParticleEffect orb = ParticleEffect.dust(color, 1.4f);
        Shape ring = Shape.circle(0.8, 24);
        return ParticleAnimation.builder()
                .duration(40)
                .loop(true)
                .interval(2)
                .frame(f -> {
                    f.draw(dust, ring.rotateY(f.tick() * 9), 0, 0.1, 0);
                    double t = Math.toRadians(f.tick() * 18);
                    double y = 1 + 0.3 * Math.sin(t / 2);
                    f.spawn(orb, Math.cos(t) * 0.9, y, Math.sin(t) * 0.9);
                    f.spawn(orb, -Math.cos(t) * 0.9, y, -Math.sin(t) * 0.9);
                })
                .build();
    }

    /** Vertical bars on a circle plus top and bottom rings. */
    private static Shape cage(double radius, double height, int bars) {
        Shape out = Shape.circle(radius, bars * 3).translate(0, 0.05, 0)
                .plus(Shape.circle(radius, bars * 3).translate(0, height, 0));
        for (int i = 0; i < bars; i++) {
            double a = 2 * Math.PI * i / bars;
            double x = Math.cos(a) * radius;
            double z = Math.sin(a) * radius;
            out = out.plus(Shape.line(new Vector(x, 0, z), new Vector(x, height, z), 10));
        }
        return out;
    }

    private static Sound sound(String key, float volume, float pitch) {
        return Sound.sound(Key.key(key), Sound.Source.MASTER, volume, pitch);
    }

    /** Full-saturation colour for a hue 0..1. */
    private static Color hsv(float hue) {
        float h = (hue % 1f) * 6f;
        int sector = (int) h;
        float f = h - sector;
        int up = Math.round(255 * f);
        int down = 255 - up;
        return switch (sector) {
            case 0 -> Color.fromRGB(255, up, 0);
            case 1 -> Color.fromRGB(down, 255, 0);
            case 2 -> Color.fromRGB(0, 255, up);
            case 3 -> Color.fromRGB(0, down, 255);
            case 4 -> Color.fromRGB(up, 0, 255);
            default -> Color.fromRGB(255, 0, down);
        };
    }
}
