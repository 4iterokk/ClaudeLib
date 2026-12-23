package dev.claudelib.core.hologram;

import dev.claudelib.api.action.ActionScript;
import dev.claudelib.api.hologram.Hologram;
import dev.claudelib.api.hologram.HologramClick;
import dev.claudelib.api.hologram.HologramDefinition;
import dev.claudelib.api.hologram.HologramService;
import dev.claudelib.api.hologram.HologramType;
import dev.claudelib.api.hologram.HologramUnavailableException;
import dev.claudelib.api.menu.ClickKind;
import dev.claudelib.api.menu.MenuContext;
import dev.claudelib.core.Core;
import dev.claudelib.core.hologram.packet.PacketBridge;
import dev.claudelib.core.util.Keys;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/** {@link HologramService} implementation; drives all holograms from one main-thread task. */
public final class HologramServiceImpl implements HologramService {

    /** PDC marker on every hologram entity. */
    public static final NamespacedKey MARKER = new NamespacedKey("claudelib", "hologram");
    private static final String PACKETEVENTS = "packetevents";

    /** Line of a hologram, target of a click. */
    public record Target(BaseHologram hologram, int line) {
    }

    private final Core core;
    private final Map<String, BaseHologram> holograms = new LinkedHashMap<>();
    private final Map<UUID, Target> entityTargets = new HashMap<>();
    private final Map<UUID, Integer> lastClick = new HashMap<>();
    private PacketBridge packets;
    private BukkitTask task;
    private int ticks;

    public HologramServiceImpl(Core core) {
        this.core = core;
    }

    public Core core() {
        return core;
    }

    // ---- HologramService -------------------------------------------------------------------

    @Override
    public Hologram spawn(HologramDefinition def) {
        if (!isAvailable(def.type())) {
            throw new HologramUnavailableException("Hologram type " + def.type()
                    + " needs the packetevents plugin (softdepend: [packetevents] in your plugin.yml)");
        }
        String key = Keys.namespaced(def.owner(), def.id());
        BaseHologram old = holograms.remove(key);
        if (old != null) {
            old.kill();
        }
        ActionScript script = null;
        if (!def.actions().isEmpty()) {
            script = core.actions().compile(def.owner(), def.actions());
            script.errors().forEach(e -> def.owner().getLogger().warning("Hologram " + def.id() + ": " + e));
        }
        BaseHologram holo = switch (def.type()) {
            case ARMOR_STAND -> new ArmorStandHologram(this, def, script);
            case DISPLAY -> new DisplayHologram(this, def, script);
            case PACKET -> packets().create(this, def, script);
        };
        holograms.put(key, holo);
        holo.spawn();
        startTask();
        return holo;
    }

    @Override
    public Optional<Hologram> find(Plugin owner, String id) {
        return Optional.ofNullable(holograms.get(Keys.namespaced(owner, id)));
    }

    @Override
    public Collection<Hologram> all(Plugin owner) {
        return holograms.values().stream().filter(h -> h.owner().equals(owner)).map(h -> (Hologram) h).toList();
    }

    @Override
    public Collection<Hologram> all() {
        return List.copyOf(holograms.values());
    }

    @Override
    public boolean remove(Plugin owner, String id) {
        BaseHologram h = holograms.remove(Keys.namespaced(owner, id));
        if (h == null) {
            return false;
        }
        h.kill();
        stopTaskIfIdle();
        return true;
    }

    @Override
    public void removeAll(Plugin owner) {
        for (BaseHologram h : new ArrayList<>(holograms.values())) {
            if (h.owner().equals(owner)) {
                remove(h);
            }
        }
    }

    @Override
    public boolean isAvailable(HologramType type) {
        return type != HologramType.PACKET || Bukkit.getPluginManager().getPlugin(PACKETEVENTS) != null;
    }

    // ---- internals -------------------------------------------------------------------------

    void remove(BaseHologram h) {
        if (holograms.remove(Keys.namespaced(h.owner(), h.id()), h)) {
            h.kill();
            stopTaskIfIdle();
        }
    }

    private PacketBridge packets() {
        if (packets == null) {
            packets = new PacketBridge(this);
        }
        return packets;
    }

    void track(Entity e, BaseHologram h, int line) {
        entityTargets.put(e.getUniqueId(), new Target(h, line));
    }

    void untrack(Entity e) {
        entityTargets.remove(e.getUniqueId());
    }

    /** Hologram line of a server entity, if it belongs to one. */
    public Optional<Target> target(Entity e) {
        return Optional.ofNullable(entityTargets.get(e.getUniqueId()));
    }

    public static boolean isHologramEntity(Entity e) {
        return e.getPersistentDataContainer().has(MARKER, PersistentDataType.BYTE);
    }

    /** Handles a click (main thread). */
    public void click(Player player, Target target, boolean left) {
        BaseHologram h = target.hologram();
        if (!h.isSpawned() || !h.clickable() || !h.canSee(player) || !h.canClick(player, target.line())) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        int cooldown = Math.max(1, core.config().clickCooldownTicks());
        Integer last = lastClick.get(player.getUniqueId());
        if (last != null && now - last < cooldown) {
            return;
        }
        lastClick.put(player.getUniqueId(), now);
        boolean sneak = player.isSneaking();
        ClickKind kind = left ? (sneak ? ClickKind.SHIFT_LEFT : ClickKind.LEFT)
                : (sneak ? ClickKind.SHIFT_RIGHT : ClickKind.RIGHT);
        HologramClick click = new HologramClick(player, h, target.line(), kind);
        h.clickHandler().ifPresent(handler -> {
            try {
                handler.onClick(click);
            } catch (RuntimeException ex) {
                h.owner().getLogger().log(Level.SEVERE, "Hologram " + h.id() + " click handler failed", ex);
            }
        });
        ActionScript script = h.script();
        if (script != null && h.isSpawned()) {
            script.run(player, MenuContext.builder()
                    .arg("hologram", h.id())
                    .arg("line", String.valueOf(target.line()))
                    .arg("click", kind.name().toLowerCase(java.util.Locale.ROOT))
                    .build());
        }
    }

    public void onJoin(Player player) {
        holograms.values().forEach(h -> h.onJoin(player));
    }

    /** Client-side entities of the player are gone (quit, world change, respawn). */
    public void forget(Player player, boolean quit) {
        holograms.values().forEach(h -> h.forget(player));
        if (quit) {
            lastClick.remove(player.getUniqueId());
        }
    }

    private void startTask() {
        if (task == null) {
            task = Bukkit.getScheduler().runTaskTimer(core.plugin(), this::tick, 1L, 1L);
        }
    }

    private void stopTaskIfIdle() {
        if (holograms.isEmpty() && task != null) {
            task.cancel();
            task = null;
        }
    }

    private void tick() {
        ticks++;
        if (packets != null) {
            packets.tick();
        }
        for (BaseHologram h : new ArrayList<>(holograms.values())) {
            try {
                h.tick(ticks);
            } catch (RuntimeException ex) {
                h.owner().getLogger().log(Level.SEVERE, "Hologram " + h.id() + " tick failed", ex);
            }
        }
    }

    /** ClaudeLib disables: remove everything. */
    public void shutdown() {
        for (BaseHologram h : new ArrayList<>(holograms.values())) {
            remove(h);
        }
        if (task != null) {
            task.cancel();
            task = null;
        }
        if (packets != null) {
            packets.shutdown();
            packets = null;
        }
        entityTargets.clear();
        lastClick.clear();
    }
}
