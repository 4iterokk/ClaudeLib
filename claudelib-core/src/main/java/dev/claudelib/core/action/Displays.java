package dev.claudelib.core.action;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/** Timed boss bars and repeating action bars shown by actions. Main thread only. */
public final class Displays {

    /** A boss bar shown to one player. */
    private record Shown(BossBar bar, BukkitTask task) {
    }

    private final Plugin plugin;
    private final Map<UUID, Map<String, Shown>> bars = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> actionBars = new ConcurrentHashMap<>();

    public Displays(Plugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Shows {@code bar} under {@code id}, replacing the player's previous bar with that id.
     *
     * @param ticks     how long; {@code <= 0} = until hidden
     * @param countdown progress runs down to 0 over {@code ticks}
     */
    public void showBar(Player player, String id, BossBar bar, int ticks, boolean countdown) {
        hideBar(player, id);
        player.showBossBar(bar);
        BukkitTask task = null;
        if (ticks > 0) {
            if (countdown) {
                float start = bar.progress();
                int[] left = {ticks};
                int step = 2;
                task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
                    left[0] -= step;
                    if (left[0] <= 0 || !player.isOnline()) {
                        hideBar(player, id);
                    } else {
                        bar.progress(Math.max(0f, Math.min(1f, start * left[0] / ticks)));
                    }
                }, step, step);
            } else {
                task = Bukkit.getScheduler().runTaskLater(plugin, () -> hideBar(player, id), ticks);
            }
        }
        bars.computeIfAbsent(player.getUniqueId(), u -> new ConcurrentHashMap<>()).put(id, new Shown(bar, task));
    }

    /** @return the bar currently shown under {@code id} */
    public Optional<BossBar> bar(Player player, String id) {
        Map<String, Shown> map = bars.get(player.getUniqueId());
        return Optional.ofNullable(map == null ? null : map.get(id)).map(Shown::bar);
    }

    public boolean hideBar(Player player, String id) {
        Map<String, Shown> map = bars.get(player.getUniqueId());
        Shown s = map == null ? null : map.remove(id);
        if (s == null) {
            return false;
        }
        if (s.task() != null) {
            s.task().cancel();
        }
        player.hideBossBar(s.bar());
        return true;
    }

    public void hideBars(Player player) {
        Map<String, Shown> map = bars.get(player.getUniqueId());
        if (map != null) {
            for (String id : Map.copyOf(map).keySet()) {
                hideBar(player, id);
            }
            bars.remove(player.getUniqueId());
        }
    }

    /** Shows an action bar and keeps re-sending it until {@code ticks} passed (vanilla fades after ~2s). */
    public void actionBar(Player player, Component text, int ticks) {
        BukkitTask old = actionBars.remove(player.getUniqueId());
        if (old != null) {
            old.cancel();
        }
        player.sendActionBar(text);
        if (ticks <= 40) {
            return;
        }
        int[] left = {ticks};
        int period = 20;
        actionBars.put(player.getUniqueId(), Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            left[0] -= period;
            if (left[0] <= 20 || !player.isOnline()) {
                BukkitTask t = actionBars.remove(player.getUniqueId());
                if (t != null) {
                    t.cancel();
                }
            }
            if (player.isOnline()) {
                player.sendActionBar(text);
            }
        }, period, period));
    }

    /** Player quit. */
    public void forget(Player player) {
        hideBars(player);
        BukkitTask t = actionBars.remove(player.getUniqueId());
        if (t != null) {
            t.cancel();
        }
    }

    /** Plugin disable: hide everything. */
    public void clear() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            forget(p);
        }
        bars.clear();
        actionBars.values().forEach(BukkitTask::cancel);
        actionBars.clear();
    }
}
