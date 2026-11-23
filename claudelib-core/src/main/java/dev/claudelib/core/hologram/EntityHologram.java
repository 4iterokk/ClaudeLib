package dev.claudelib.core.hologram;

import dev.claudelib.api.action.ActionScript;
import dev.claudelib.api.hologram.HologramDefinition;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

/**
 * Base of backends made of real, non-persistent server entities. Non-persistent entities vanish
 * when their chunk unloads, so the hologram re-spawns itself once the chunk is loaded again.
 */
abstract class EntityHologram extends BaseHologram {

    /** Entities of every line (index = line). */
    protected final List<List<Entity>> entities = new ArrayList<>();
    private boolean present;

    EntityHologram(HologramServiceImpl service, HologramDefinition def, ActionScript script) {
        super(service, def, script);
    }

    /** Spawns the entities of one line at the bottom of its slot ({@code bottom} = absolute y). */
    protected abstract List<Entity> spawnLine(int index, Location bottom);

    @Override
    protected final void spawn() {
        if (!location.isChunkLoaded()) {
            return; // tick() spawns it once the chunk is loaded
        }
        double[] bottoms = bottoms();
        for (int i = 0; i < lines.size(); i++) {
            Location at = location.clone().add(0, bottoms[i], 0);
            List<Entity> line = new ArrayList<>(spawnLine(i, at));
            if (clickable()) {
                line.add(spawnClickBox(i, at));
            }
            entities.add(line);
            for (Entity e : line) {
                service.track(e, this, i);
            }
        }
        present = true;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (canSee(p) != settings.visibleByDefault()) {
                applyVisibility(p);
            }
        }
    }

    @Override
    protected final void despawn() {
        for (List<Entity> line : entities) {
            for (Entity e : line) {
                service.untrack(e);
                e.remove();
            }
        }
        entities.clear();
        present = false;
    }

    private Entity spawnClickBox(int index, Location bottom) {
        return bottom.getWorld().spawn(bottom, Interaction.class, e -> {
            e.setInteractionWidth(settings.clickWidth());
            e.setInteractionHeight((float) height(index));
            e.setResponsive(true);
            prepare(e);
        });
    }

    /** Common setup for every spawned entity: not saved, marked, initial visibility. */
    protected void prepare(Entity e) {
        e.setPersistent(false);
        e.setInvulnerable(true);
        e.setSilent(true);
        e.setGravity(false);
        e.setVisibleByDefault(settings.visibleByDefault());
        e.getPersistentDataContainer().set(HologramServiceImpl.MARKER, PersistentDataType.BYTE, (byte) 1);
    }

    @Override
    protected void applyVisibility(Player player) {
        boolean see = canSee(player);
        for (List<Entity> line : entities) {
            for (Entity e : line) {
                if (see) {
                    player.showEntity(service.core().plugin(), e);
                } else {
                    player.hideEntity(service.core().plugin(), e);
                }
            }
        }
    }

    @Override
    protected void onJoin(Player player) {
        if (canSee(player) != settings.visibleByDefault()) {
            applyVisibility(player);
        }
    }

    @Override
    protected void tick(int now) {
        if (now % 20 == 0 && needsRespawn()) {
            despawn();
            spawn();
        }
        if (present) {
            super.tick(now);
        }
    }

    private boolean needsRespawn() {
        if (!present) {
            return location.isChunkLoaded();
        }
        for (List<Entity> line : entities) {
            for (Entity e : line) {
                if (!e.isValid()) {
                    return location.isChunkLoaded();
                }
            }
        }
        return false;
    }
}
