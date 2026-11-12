package dev.claudelib.core.menu;

import dev.claudelib.api.menu.MenuAnimation;
import dev.claudelib.core.Core;
import dev.claudelib.core.Ctx;
import dev.claudelib.core.util.Sounds;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

/**
 * Plays {@code animation:} blocks of open menus: reveals slots frame by frame after opening.
 *
 * <p>One shared 1-tick timer drives all playing sessions; it runs only while some animation is
 * playing. Per-session progress lives in {@link Playback} (owned by the session), so a session
 * without {@code animation:} costs nothing. Main thread only.
 */
public final class AnimationEngine {

    /** Animation progress of one session. */
    public static final class Playback {
        private final MenuAnimation animation;
        private final boolean[] hidden;
        private int elapsed;
        private int nextFrame;
        private boolean finished;

        Playback(MenuAnimation animation, int size) {
            this.animation = animation;
            this.hidden = new boolean[size];
            for (MenuAnimation.Frame frame : animation.frames()) {
                for (int slot : frame.slots()) {
                    if (slot >= 0 && slot < size) {
                        hidden[slot] = true;
                    }
                }
            }
        }

        /** @return whether the slot has not appeared yet */
        public boolean hidden(int slot) {
            return !finished && slot >= 0 && slot < hidden.length && hidden[slot];
        }

        public boolean finished() {
            return finished;
        }

        public MenuAnimation animation() {
            return animation;
        }

        /** @return ticks since the animation started */
        public int elapsed() {
            return elapsed;
        }
    }

    private final Core core;
    private final Set<MenuSessionImpl> playing = new LinkedHashSet<>();
    private BukkitTask task;

    public AnimationEngine(Core core) {
        this.core = core;
    }

    /**
     * Creates the playback state for a new session, before its first render.
     *
     * @param animation the menu's animation
     * @param size      menu size
     * @return state, empty when there is nothing to animate
     */
    Optional<Playback> prepare(Optional<MenuAnimation> animation, int size) {
        return animation.filter(a -> !a.frames().isEmpty()).map(a -> new Playback(a, size));
    }

    /** Starts playing after the inventory is open: shows tick-0 frames and schedules the rest. */
    void start(MenuSessionImpl session) {
        Playback p = session.playback();
        if (p == null || p.finished || session.isClosed()) {
            return;
        }
        advance(session, p);
        if (!p.finished) {
            playing.add(session);
            ensureTask();
        }
    }

    /**
     * Shows every remaining slot and finishes the animation.
     *
     * @return whether an animation was playing
     */
    public boolean skip(MenuSessionImpl session) {
        Playback p = session.playback();
        if (p == null || p.finished || session.isClosed()) {
            return false;
        }
        List<Integer> rest = new ArrayList<>();
        for (int slot = 0; slot < p.hidden.length; slot++) {
            if (p.hidden[slot]) {
                p.hidden[slot] = false;
                rest.add(slot);
            }
        }
        p.nextFrame = p.animation.frames().size();
        session.reveal(rest);
        finish(session, p);
        cancelIfIdle();
        return true;
    }

    /** Session ended: stop without running finish actions. */
    void stop(MenuSessionImpl session) {
        playing.remove(session);
        Playback p = session.playback();
        if (p != null) {
            p.finished = true;
        }
        cancelIfIdle();
    }

    /** Plugin disable. */
    public void shutdown() {
        playing.forEach(s -> {
            if (s.playback() != null) {
                s.playback().finished = true;
            }
        });
        playing.clear();
        cancelIfIdle();
    }

    /** @return number of sessions currently animating */
    public int playingCount() {
        return playing.size();
    }

    // ---- internals -------------------------------------------------------------------------

    private void ensureTask() {
        if (task == null) {
            task = Bukkit.getScheduler().runTaskTimer(core.plugin(), this::tick, 1L, 1L);
        }
    }

    private void cancelIfIdle() {
        if (playing.isEmpty() && task != null) {
            task.cancel();
            task = null;
        }
    }

    private void tick() {
        for (MenuSessionImpl session : List.copyOf(playing)) {
            Playback p = session.playback();
            if (p == null || p.finished || session.isClosed() || !session.player().isOnline()) {
                playing.remove(session);
                continue;
            }
            p.elapsed++;
            try {
                advance(session, p);
            } catch (RuntimeException e) {
                core.plugin().getLogger().log(Level.WARNING, "Animation of menu " + session.menu().id()
                        + " failed; showing all slots", e);
                skip(session);
            }
            if (p.finished) {
                playing.remove(session);
            }
        }
        cancelIfIdle();
    }

    /** Reveals all frames whose tick has come; finishes after the last one. */
    private void advance(MenuSessionImpl session, Playback p) {
        List<MenuAnimation.Frame> frames = p.animation.frames();
        List<Integer> revealed = new ArrayList<>();
        while (p.nextFrame < frames.size() && frames.get(p.nextFrame).tick() <= p.elapsed) {
            for (int slot : frames.get(p.nextFrame).slots()) {
                if (slot >= 0 && slot < p.hidden.length && p.hidden[slot]) {
                    p.hidden[slot] = false;
                    revealed.add(slot);
                }
            }
            p.nextFrame++;
        }
        if (!revealed.isEmpty()) {
            session.reveal(revealed);
            play(session.player(), p.animation.sound());
        }
        if (p.nextFrame >= frames.size()) {
            finish(session, p);
        }
    }

    private void finish(MenuSessionImpl session, Playback p) {
        if (p.finished) {
            return;
        }
        p.finished = true;
        playing.remove(session);
        play(session.player(), p.animation.finishSound());
        if (!p.animation.finishActions().isEmpty() && !session.isClosed()) {
            core.actions().runAll(p.animation.finishActions(), Ctx.of(core, session));
        }
    }

    private static void play(Player player, Optional<String> sound) {
        sound.flatMap(Sounds::parse).ifPresent(s -> player.playSound(s, Sound.Emitter.self()));
    }
}
