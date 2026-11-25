package dev.claudelib.api.particle;

/**
 * Draws one frame of a {@link ParticleAnimation} stage. With {@link ParticleBackend#PACKET} it runs off
 * the main thread; see {@link ParticleFrame} for what is safe.
 *
 * <pre>{@code
 * FrameRenderer pulse = f -> f.draw(ParticleEffect.dust(Color.LIME, 1f), Shape.circle(0.5 + f.progress() * 2, 40));
 * }</pre>
 */
@FunctionalInterface
public interface FrameRenderer {

    /**
     * Spawns this frame's particles.
     *
     * <pre>{@code f -> f.spawn(ParticleEffect.of(Particle.FLAME), 0, 1, 0) }</pre>
     *
     * @param frame current frame
     */
    void render(ParticleFrame frame);
}
