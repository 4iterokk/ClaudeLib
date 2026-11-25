package dev.claudelib.core.particle;

import dev.claudelib.api.particle.ParticleAnimation;
import dev.claudelib.api.particle.ParticleBackend;
import dev.claudelib.api.particle.ParticleEffect;
import dev.claudelib.api.particle.ParticlePresets;
import dev.claudelib.api.particle.ParticleService;
import dev.claudelib.api.particle.ParticleTarget;
import dev.claudelib.api.particle.ParticleTask;
import dev.claudelib.api.particle.Shape;
import dev.claudelib.core.Core;
import dev.claudelib.core.particle.packet.PacketParticles;
import dev.claudelib.core.registry.OwnedRegistry;
import dev.claudelib.core.util.Keys;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * {@link ParticleService} implementation. One main-thread task refreshes origins and viewers and renders
 * BUKKIT animations; one async task renders PACKET animations, so their frame math and packet encoding
 * never cost main-thread time. Nothing runs while no animation plays.
 */
public final class ParticleServiceImpl implements ParticleService {

    private static final String PACKETEVENTS = "packetevents";
    private static final double ONE_SHOT_DISTANCE = 32;
    /** Viewer lists are refreshed every this many ticks (and on world change). */
    private static final int VIEWER_REFRESH = 5;

    private final Core core;
    private final OwnedRegistry<ParticleAnimation> named = new OwnedRegistry<>();
    private final List<RunningAnimation> running = new CopyOnWriteArrayList<>();
    private final AtomicBoolean asyncBusy = new AtomicBoolean();
    private final Location scratch = new Location(null, 0, 0, 0);
    private volatile PacketParticles packets;
    private boolean builtins;
    private BukkitTask mainTask;
    private BukkitTask asyncTask;

    public ParticleServiceImpl(Core core) {
        this.core = core;
    }

    // ---- ParticleService -------------------------------------------------------------------

    @Override
    public ParticleTask play(Plugin owner, ParticleAnimation animation, ParticleTarget target) {
        return start(owner, animation, target, null);
    }

    @Override
    public ParticleTask play(Plugin owner, ParticleAnimation animation, ParticleTarget target,
                             Collection<? extends Player> viewers) {
        return start(owner, animation, target, List.copyOf(viewers));
    }

    private ParticleTask start(Plugin owner, ParticleAnimation animation, ParticleTarget target, List<Player> only) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(animation, "animation");
        Objects.requireNonNull(target, "target");
        RunningAnimation r = new RunningAnimation(this, owner, animation, target, only, resolve(animation.backend()));
        if (!updateOrigin(r)) {
            r.cancelled = true;
            callbacks(r);
            return r;
        }
        r.viewers = viewers(r);
        r.mainTicks = 1;
        running.add(r);
        startTasks();
        return r;
    }

    @Override
    public void spawn(ParticleEffect effect, Location at) {
        draw(effect, Shape.point(), at);
    }

    @Override
    public void spawn(ParticleEffect effect, Location at, Collection<? extends Player> viewers) {
        draw(effect, Shape.point(), at, viewers);
    }

    @Override
    public void draw(ParticleEffect effect, Shape shape, Location at) {
        World world = Objects.requireNonNull(at.getWorld(), "location world");
        once(effect, shape, at, nearby(world, at.getX(), at.getY(), at.getZ(), ONE_SHOT_DISTANCE, null));
    }

    @Override
    public void draw(ParticleEffect effect, Shape shape, Location at, Collection<? extends Player> viewers) {
        World world = Objects.requireNonNull(at.getWorld(), "location world");
        List<Player> out = new ArrayList<>(viewers.size());
        for (Player p : viewers) {
            if (p.isOnline() && p.getWorld().equals(world)) {
                out.add(p);
            }
        }
        once(effect, shape, at, out);
    }

    private void once(ParticleEffect effect, Shape shape, Location at, List<Player> players) {
        if (players.isEmpty() || shape.isEmpty()) {
            return;
        }
        ParticleBackend backend = defaultBackend();
        ParticleSink sink = sink(backend, toViewers(players, backend));
        for (int i = 0, n = Math.min(shape.size(), FrameImpl.MAX_PER_FRAME); i < n; i++) {
            sink.emit(effect, at.getX() + shape.x(i), at.getY() + shape.y(i), at.getZ() + shape.z(i));
        }
        sink.flush();
    }

    @Override
    public void register(Plugin owner, String id, ParticleAnimation animation) {
        Objects.requireNonNull(animation, "animation");
        ensureBuiltins();
        named.put(Keys.namespaced(owner, Keys.requireSimple(id)), owner, animation, animation.toString());
    }

    @Override
    public boolean unregister(Plugin owner, String id) {
        return named.remove(Keys.namespaced(owner, id), owner);
    }

    @Override
    public Optional<ParticleAnimation> find(String key) {
        ensureBuiltins();
        String k = key.trim().toLowerCase(Locale.ROOT);
        if (k.indexOf(':') >= 0) {
            return named.get(k).map(OwnedRegistry.Entry::value);
        }
        ParticleAnimation found = null;
        for (OwnedRegistry.Entry<ParticleAnimation> e : named.entries()) {
            if (e.key().endsWith(":" + k)) {
                if (found != null) {
                    return Optional.empty(); // ambiguous: needs plugin:id
                }
                found = e.value();
            }
        }
        return Optional.ofNullable(found);
    }

    @Override
    public Set<String> keys() {
        ensureBuiltins();
        return named.keys();
    }

    @Override
    public Collection<ParticleTask> running(Plugin owner) {
        return running.stream().filter(r -> r.owner.equals(owner) && !r.done()).map(r -> (ParticleTask) r).toList();
    }

    @Override
    public Collection<ParticleTask> running() {
        return running.stream().filter(r -> !r.done()).map(r -> (ParticleTask) r).toList();
    }

    @Override
    public void cancelAll(Plugin owner) {
        for (RunningAnimation r : running) {
            if (r.owner.equals(owner)) {
                r.cancel();
                finish(r);
            }
        }
        stopTasksIfIdle();
    }

    @Override
    public boolean isAvailable(ParticleBackend backend) {
        if (backend != ParticleBackend.PACKET) {
            return true;
        }
        Plugin pe = Bukkit.getPluginManager().getPlugin(PACKETEVENTS);
        return pe != null && pe.isEnabled() && packets().ready();
    }

    @Override
    public ParticleBackend defaultBackend() {
        return isAvailable(ParticleBackend.PACKET) ? ParticleBackend.PACKET : ParticleBackend.BUKKIT;
    }

    // ---- internals -------------------------------------------------------------------------

    /** Removes a plugin's named animations and stops its running ones. */
    public void unload(Plugin owner) {
        cancelAll(owner);
        named.removeAll(owner);
    }

    /** Named animation registry, for the registry dump. */
    public OwnedRegistry<ParticleAnimation> raw() {
        ensureBuiltins();
        return named;
    }

    private ParticleBackend resolve(ParticleBackend requested) {
        return switch (requested) {
            case BUKKIT -> ParticleBackend.BUKKIT;
            case AUTO -> defaultBackend();
            case PACKET -> {
                if (isAvailable(ParticleBackend.PACKET)) {
                    yield ParticleBackend.PACKET;
                }
                core.actions().warnOnce("particles:packet", core.plugin(),
                        "A particle animation asked for the PACKET backend but packetevents is not installed;"
                                + " using BUKKIT");
                yield ParticleBackend.BUKKIT;
            }
        };
    }

    private PacketParticles packets() {
        PacketParticles p = packets;
        if (p == null) {
            p = new PacketParticles();
            packets = p;
        }
        return p;
    }

    private ParticleSink sink(ParticleBackend backend, List<ParticleSink.Viewer> viewers) {
        return backend == ParticleBackend.PACKET ? packets().sink(viewers) : ParticleSink.bukkit(viewers);
    }

    private List<ParticleSink.Viewer> toViewers(List<Player> players, ParticleBackend backend) {
        List<ParticleSink.Viewer> out = new ArrayList<>(players.size());
        PacketParticles p = backend == ParticleBackend.PACKET ? packets() : null;
        for (Player player : players) {
            out.add(new ParticleSink.Viewer(player, p == null ? null : p.user(player)));
        }
        return out;
    }

    /** Players within {@code distance} of a point, from {@code pool} or the whole world (main thread). */
    private List<Player> nearby(World world, double x, double y, double z, double distance,
                                Collection<? extends Player> pool) {
        double max = distance * distance;
        List<Player> out = new ArrayList<>();
        for (Player p : pool == null ? world.getPlayers() : pool) {
            if (!p.isOnline() || !p.getWorld().equals(world)) {
                continue;
            }
            p.getLocation(scratch);
            double dx = scratch.getX() - x;
            double dy = scratch.getY() - y;
            double dz = scratch.getZ() - z;
            if (dx * dx + dy * dy + dz * dz <= max) {
                out.add(p);
            }
        }
        return out;
    }

    private List<ParticleSink.Viewer> viewers(RunningAnimation r) {
        FrameImpl.Origin o = r.origin;
        List<Player> players = nearby(o.world(), o.x(), o.y(), o.z(), r.animation.viewDistance(), r.only);
        return List.copyOf(toViewers(players, r.backend));
    }

    /** Refreshes the origin of a following animation; false if its entity is gone. */
    private boolean updateOrigin(RunningAnimation r) {
        return switch (r.target) {
            case ParticleTarget.At at -> {
                if (r.origin == null) {
                    r.origin = FrameImpl.Origin.of(at.location());
                }
                yield Bukkit.getWorld(r.origin.world().getUID()) != null;
            }
            case ParticleTarget.Follow follow -> {
                Entity e = follow.entity();
                if (!e.isValid()) {
                    yield false;
                }
                Location l = e.getLocation(scratch);
                FrameImpl.Origin old = r.origin;
                r.origin = new FrameImpl.Origin(l.getWorld(), l.getX() + follow.dx(), l.getY() + follow.dy(),
                        l.getZ() + follow.dz(), l.getYaw(), l.getPitch());
                if (old != null && !old.world().equals(l.getWorld())) {
                    r.mainTicks = 0; // world changed: refresh viewers now
                }
                yield true;
            }
        };
    }

    private void startTasks() {
        if (mainTask == null) {
            mainTask = Bukkit.getScheduler().runTaskTimer(core.plugin(), this::tickMain, 1L, 1L);
        }
        if (asyncTask == null) {
            asyncTask = Bukkit.getScheduler().runTaskTimerAsynchronously(core.plugin(), this::tickAsync, 1L, 1L);
        }
    }

    private void stopTasksIfIdle() {
        if (!running.isEmpty()) {
            return;
        }
        if (mainTask != null) {
            mainTask.cancel();
            mainTask = null;
        }
        if (asyncTask != null) {
            asyncTask.cancel();
            asyncTask = null;
        }
    }

    private void tickMain() {
        for (RunningAnimation r : running) {
            if (r.cancelled || r.ended || !r.owner.isEnabled()) {
                if (!r.owner.isEnabled()) {
                    r.cancel();
                }
                finish(r);
                continue;
            }
            if (!updateOrigin(r)) {
                r.cancel();
                finish(r);
                continue;
            }
            if (r.mainTicks++ % VIEWER_REFRESH == 0) {
                r.viewers = viewers(r);
            }
            if (r.backend == ParticleBackend.BUKKIT) {
                render(r);
            }
        }
        stopTasksIfIdle();
    }

    private void tickAsync() {
        if (!asyncBusy.compareAndSet(false, true)) {
            return; // previous frame still being sent: skip instead of overlapping
        }
        try {
            for (RunningAnimation r : running) {
                if (r.backend == ParticleBackend.PACKET) {
                    render(r);
                }
            }
        } finally {
            asyncBusy.set(false);
        }
    }

    /** Draws the next frame of an animation on the calling (render) thread. */
    private void render(RunningAnimation r) {
        if (r.cancelled || r.ended || r.done()) {
            return;
        }
        ParticleAnimation a = r.animation;
        int duration = a.duration();
        int t = r.elapsed;
        if (duration > 0 && t >= duration && !a.loop()) {
            r.ended = true;
            return;
        }
        r.elapsed = t + 1;
        int local = duration > 0 && a.loop() ? t % duration : t;
        List<ParticleSink.Viewer> viewers = r.viewers;
        if (viewers.isEmpty()) {
            return; // nobody near: skip the math entirely
        }
        FrameImpl.Origin origin = r.origin;
        double total = a.infinite() ? 0 : local / (double) Math.max(1, duration - 1);
        ParticleSink sink = sink(r.backend, viewers);
        FrameImpl frame = r.frame;
        frame.begin(local, Math.min(1, total), origin, viewers.size(), sink);
        int interval = a.interval();
        try {
            for (ParticleAnimation.Stage s : a.stages()) {
                if (local < s.from() || local >= s.to() || (local - s.from()) % interval != 0) {
                    continue;
                }
                int end = s.to() == ParticleAnimation.FOREVER ? duration : (duration > 0 ? Math.min(s.to(), duration) : s.to());
                double progress = end <= s.from() ? 0 : Math.min(1, (local - s.from()) / (double) Math.max(1, end - s.from() - 1));
                frame.stage(local - s.from(), progress);
                s.renderer().render(frame);
            }
        } catch (RuntimeException ex) {
            r.owner.getLogger().log(Level.SEVERE, "Particle animation " + a + " failed at tick " + local
                    + "; it was cancelled", ex);
            r.cancel();
        } finally {
            if (frame.capped()) {
                core.actions().warnOnce("particles:cap", r.owner, "A particle animation frame of " + r.owner.getName()
                        + " exceeded " + FrameImpl.MAX_PER_FRAME + " particles; the rest were dropped");
            }
            sink.flush();
            List<Sound> sounds = frame.sounds().isEmpty() ? List.of() : List.copyOf(frame.sounds());
            frame.end();
            if (!sounds.isEmpty()) {
                playSounds(sounds, viewers, origin);
            }
        }
    }

    private void playSounds(List<Sound> sounds, List<ParticleSink.Viewer> viewers, FrameImpl.Origin o) {
        Runnable play = () -> {
            for (ParticleSink.Viewer v : viewers) {
                if (v.player().isOnline() && v.player().getWorld().equals(o.world())) {
                    sounds.forEach(s -> v.player().playSound(s, o.x(), o.y(), o.z()));
                }
            }
        };
        if (Bukkit.isPrimaryThread()) {
            play.run();
        } else if (core.plugin().isEnabled()) {
            Bukkit.getScheduler().runTask(core.plugin(), play);
        }
    }

    /** Removes a finished/cancelled animation and runs its callbacks (main thread). */
    private void finish(RunningAnimation r) {
        running.remove(r);
        callbacks(r);
    }

    private void callbacks(RunningAnimation r) {
        for (Consumer<ParticleTask> cb : r.finish()) {
            callback(r, cb);
        }
    }

    /** Runs one whenDone callback on the main thread, unless its plugin is disabled. */
    void callback(RunningAnimation r, Consumer<ParticleTask> cb) {
        if (!r.owner.isEnabled()) {
            return;
        }
        Runnable run = () -> {
            try {
                cb.accept(r);
            } catch (RuntimeException ex) {
                r.owner.getLogger().log(Level.SEVERE, "Particle animation callback failed", ex);
            }
        };
        if (Bukkit.isPrimaryThread()) {
            run.run();
        } else if (core.plugin().isEnabled()) {
            Bukkit.getScheduler().runTask(core.plugin(), run);
        }
    }

    /** Registers the presets once, as {@code claudelib:<name>}. */
    private synchronized void ensureBuiltins() {
        if (builtins) {
            return;
        }
        builtins = true;
        Map<String, Supplier<ParticleAnimation>> presets = Map.of(
                "ban", ParticlePresets::ban,
                "kick", ParticlePresets::kick,
                "freeze", ParticlePresets::freeze,
                "celebrate", ParticlePresets::celebrate,
                "teleport", ParticlePresets::teleport,
                "aura", () -> ParticlePresets.aura(Color.fromRGB(0x55FFFF)));
        presets.forEach((id, preset) -> {
            try {
                ParticleAnimation a = preset.get();
                named.put(Keys.namespaced(core.plugin(), id), core.plugin(), a, "built-in preset");
            } catch (RuntimeException ex) {
                core.plugin().getLogger().log(Level.WARNING, "Particle preset " + id + " unavailable", ex);
            }
        });
    }

    /** ClaudeLib disables: stop everything. */
    public void shutdown() {
        for (RunningAnimation r : running) {
            r.cancel();
            r.finish();
        }
        running.clear();
        stopTasksIfIdle();
        packets = null;
    }
}
