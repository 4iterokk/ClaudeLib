package dev.claudelib.api.particle;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Immutable particle animation: a timeline of {@link Stage stages}, each drawing frames with a
 * {@link FrameRenderer} during a tick range. Build once (e.g. in a constant), play many times with
 * {@link ParticleService#play}. Presets live in {@link ParticlePresets}.
 *
 * <pre>{@code
 * Shape ring = Shape.circle(1, 32);
 * ParticleAnimation pulse = ParticleAnimation.builder()
 *         .stage(0, 20, f -> f.draw(ParticleEffect.dust(Color.AQUA, 1f), ring.scale(0.5 + f.progress() * 2), 0, 0.1, 0))
 *         .at(0, f -> f.sound(Sound.sound(Key.key("block.beacon.activate"), Sound.Source.MASTER, 1f, 1.5f)))
 *         .at(20, f -> f.spawn(ParticleEffect.of(Particle.FIREWORK).count(30).speed(0.2)))
 *         .viewDistance(48)
 *         .build();                                            // duration = 21 ticks (last stage end)
 * ClaudeLib.api().particles().play(this, pulse, ParticleTarget.follow(player));
 * }</pre>
 */
public final class ParticleAnimation {

    /** {@link Stage#to()} of a stage that lasts for the whole animation. */
    public static final int FOREVER = Integer.MAX_VALUE;

    /**
     * Ticks {@code [from, to)} during which a renderer draws.
     *
     * <pre>{@code new ParticleAnimation.Stage(0, 20, f -> f.spawn(effect)) }</pre>
     *
     * @param from     first tick (inclusive)
     * @param to       end tick (exclusive), {@link #FOREVER} = until the animation ends
     * @param renderer renderer
     */
    public record Stage(int from, int to, FrameRenderer renderer) {
        /**
         * Validates the range.
         *
         * <pre>{@code new ParticleAnimation.Stage(5, 10, renderer) }</pre>
         */
        public Stage {
            Objects.requireNonNull(renderer, "renderer");
            if (from < 0 || to <= from) {
                throw new IllegalArgumentException("Bad stage range [" + from + ", " + to + ")");
            }
        }
    }

    private final List<Stage> stages;
    private final int duration;
    private final boolean loop;
    private final int interval;
    private final double viewDistance;
    private final ParticleBackend backend;

    private ParticleAnimation(Builder b, int duration) {
        this.stages = List.copyOf(b.stages);
        this.duration = duration;
        this.loop = b.loop;
        this.interval = b.interval;
        this.viewDistance = b.viewDistance;
        this.backend = b.backend;
    }

    /**
     * Starts a builder.
     *
     * <pre>{@code ParticleAnimation a = ParticleAnimation.builder().duration(40).frame(f -> f.spawn(effect)).build(); }</pre>
     *
     * @return builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /** @return stages in the order they were added (renderers of one tick run in this order) */
    public List<Stage> stages() {
        return stages;
    }

    /** @return length in ticks; 0 = plays until cancelled */
    public int duration() {
        return duration;
    }

    /** @return whether it restarts after {@link #duration()} until cancelled */
    public boolean loop() {
        return loop;
    }

    /** @return ticks between frames (1 = every tick) */
    public int interval() {
        return interval;
    }

    /** @return players within this many blocks of the origin see it */
    public double viewDistance() {
        return viewDistance;
    }

    /** @return requested backend */
    public ParticleBackend backend() {
        return backend;
    }

    /** @return whether it never ends on its own */
    public boolean infinite() {
        return duration == 0 || loop;
    }

    /**
     * A builder pre-filled with this animation, e.g. to change the backend of a preset.
     *
     * <pre>{@code ParticleAnimation slow = ParticlePresets.ban().toBuilder().interval(2).build(); }</pre>
     *
     * @return builder
     */
    public Builder toBuilder() {
        Builder b = new Builder();
        b.stages.addAll(stages);
        b.duration = duration;
        b.loop = loop;
        b.interval = interval;
        b.viewDistance = viewDistance;
        b.backend = backend;
        return b;
    }

    @Override
    public String toString() {
        return "ParticleAnimation[" + stages.size() + " stages, " + (infinite() ? "infinite" : duration + " ticks")
                + ", " + backend + "]";
    }

    /**
     * Builder for {@link ParticleAnimation}.
     *
     * <pre>{@code
     * ParticleAnimation.builder()
     *         .duration(60).loop(true).interval(2)
     *         .frame(f -> f.draw(effect, Shape.circle(1, 20).rotateY(f.tick() * 6)))
     *         .backend(ParticleBackend.PACKET)
     *         .build();
     * }</pre>
     */
    public static final class Builder {
        private final List<Stage> stages = new ArrayList<>();
        private int duration = -1;
        private boolean loop;
        private int interval = 1;
        private double viewDistance = 32;
        private ParticleBackend backend = ParticleBackend.AUTO;

        private Builder() {
        }

        /**
         * Total length in ticks. Defaults to the end of the last finite stage; {@code 0} = until cancelled.
         *
         * <pre>{@code .duration(100) }</pre>
         *
         * @param ticks length
         * @return this
         */
        public Builder duration(int ticks) {
            if (ticks < 0) {
                throw new IllegalArgumentException("duration must be >= 0");
            }
            this.duration = ticks;
            return this;
        }

        /**
         * Restart after the duration until cancelled.
         *
         * <pre>{@code .duration(40).loop(true) }</pre>
         *
         * @param loop loop
         * @return this
         */
        public Builder loop(boolean loop) {
            this.loop = loop;
            return this;
        }

        /**
         * Only draw every {@code ticks} ticks (halves the cost with 2). Stage ticks still count every tick.
         *
         * <pre>{@code .interval(2) }</pre>
         *
         * @param ticks interval, at least 1
         * @return this
         */
        public Builder interval(int ticks) {
            if (ticks < 1) {
                throw new IllegalArgumentException("interval must be >= 1");
            }
            this.interval = ticks;
            return this;
        }

        /**
         * Players within this many blocks of the origin see the animation (default 32; clients hide normal
         * particles beyond 32 blocks, use {@link ParticleEffect#force(boolean)} for more).
         *
         * <pre>{@code .viewDistance(64) }</pre>
         *
         * @param blocks distance
         * @return this
         */
        public Builder viewDistance(double blocks) {
            if (blocks <= 0) {
                throw new IllegalArgumentException("viewDistance must be > 0");
            }
            this.viewDistance = blocks;
            return this;
        }

        /**
         * Backend (default {@link ParticleBackend#AUTO}).
         *
         * <pre>{@code .backend(ParticleBackend.BUKKIT) }</pre>
         *
         * @param backend backend
         * @return this
         */
        public Builder backend(ParticleBackend backend) {
            this.backend = Objects.requireNonNull(backend, "backend");
            return this;
        }

        /**
         * Renderer for every tick of the animation.
         *
         * <pre>{@code .frame(f -> f.draw(effect, ring)) }</pre>
         *
         * @param renderer renderer
         * @return this
         */
        public Builder frame(FrameRenderer renderer) {
            return stage(0, FOREVER, renderer);
        }

        /**
         * Renderer for ticks {@code [from, to)}.
         *
         * <pre>{@code .stage(20, 40, f -> f.draw(effect, bolt, 0, f.progress())) }</pre>
         *
         * @param from     first tick (inclusive)
         * @param to       end tick (exclusive)
         * @param renderer renderer
         * @return this
         */
        public Builder stage(int from, int to, FrameRenderer renderer) {
            stages.add(new Stage(from, to, renderer));
            return this;
        }

        /**
         * Renderer for a single tick.
         *
         * <pre>{@code .at(30, f -> f.spawn(ParticleEffect.of(Particle.EXPLOSION))) }</pre>
         *
         * @param tick     tick
         * @param renderer renderer
         * @return this
         */
        public Builder at(int tick, FrameRenderer renderer) {
            return stage(tick, tick + 1, renderer);
        }

        /**
         * Adds all stages of another animation, shifted to start at {@code startTick} (they may overlap
         * this one's). Its settings (duration, backend, ...) are ignored.
         *
         * <pre>{@code .include(ParticlePresets.kick(), 20) }</pre>
         *
         * @param other     animation
         * @param startTick shift
         * @return this
         */
        public Builder include(ParticleAnimation other, int startTick) {
            for (Stage s : other.stages()) {
                int to = s.to() == FOREVER
                        ? (other.duration() == 0 ? FOREVER : startTick + other.duration())
                        : startTick + s.to();
                stages.add(new Stage(startTick + s.from(), to, s.renderer()));
            }
            return this;
        }

        /**
         * Builds the animation.
         *
         * <pre>{@code ParticleAnimation a = builder.build(); }</pre>
         *
         * @return animation
         * @throws IllegalStateException if it has no stages or loops without a duration
         */
        public ParticleAnimation build() {
            if (stages.isEmpty()) {
                throw new IllegalStateException("Animation has no stages; add frame(...), stage(...) or at(...)");
            }
            int d = duration;
            if (d < 0) {
                d = 0;
                for (Stage s : stages) {
                    if (s.to() != FOREVER) {
                        d = Math.max(d, s.to());
                    }
                }
            }
            if (loop && d == 0) {
                throw new IllegalStateException("loop(true) needs a duration");
            }
            return new ParticleAnimation(this, d);
        }
    }
}
