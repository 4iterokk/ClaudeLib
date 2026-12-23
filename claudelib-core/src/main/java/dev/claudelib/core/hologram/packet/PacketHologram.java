package dev.claudelib.core.hologram.packet;

import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityType;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import dev.claudelib.api.action.ActionScript;
import dev.claudelib.api.hologram.HologramDefinition;
import dev.claudelib.api.hologram.HologramLine;
import dev.claudelib.core.hologram.BaseHologram;
import dev.claudelib.core.hologram.HologramServiceImpl;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;

/**
 * {@code PACKET}: client-side text/item display entities, rendered per viewer. Viewers are players
 * in the same world within {@code viewDistance} who {@link #canSee can see} it; re-checked every 10 ticks.
 */
final class PacketHologram extends BaseHologram {

    // Entity metadata indexes (1.20.2+ protocol).
    private static final int SCALE = 12;
    private static final int BILLBOARD = 15;
    private static final int VIEW_RANGE = 17;
    private static final int TEXT = 23;
    private static final int LINE_WIDTH = 24;
    private static final int BACKGROUND = 25;
    private static final int TEXT_FLAGS = 27;
    private static final int ITEM = 23;
    private static final int ITEM_TRANSFORM = 24;
    private static final int INTERACTION_WIDTH = 8;
    private static final int INTERACTION_HEIGHT = 9;
    private static final int INTERACTION_RESPONSE = 10;

    private static final byte FLAG_SHADOW = 0x01;
    private static final byte FLAG_SEE_THROUGH = 0x02;
    private static final byte FLAG_DEFAULT_BACKGROUND = 0x04;
    private static final byte FLAG_ALIGN_LEFT = 0x08;
    private static final byte FLAG_ALIGN_RIGHT = 0x10;

    private final PacketBridge bridge;
    /** Per line: display entity id, then the click box id when clickable. */
    private final List<int[]> ids = new ArrayList<>();
    private final Set<UUID> viewers = new HashSet<>();

    PacketHologram(PacketBridge bridge, HologramServiceImpl service, HologramDefinition def, ActionScript script) {
        super(service, def, script);
        this.bridge = bridge;
    }

    @Override
    protected void spawn() {
        for (int i = 0; i < lines.size(); i++) {
            int[] line = clickable() ? new int[] {bridge.nextId(), bridge.nextId()} : new int[] {bridge.nextId()};
            for (int id : line) {
                bridge.target(id, this, i);
            }
            ids.add(line);
        }
        updateViewers();
    }

    @Override
    protected void despawn() {
        int[] all = ids.stream().flatMapToInt(java.util.Arrays::stream).toArray();
        if (all.length > 0 && bridge.ready()) {
            for (UUID uuid : viewers) {
                Player p = Bukkit.getPlayer(uuid);
                if (p != null) {
                    bridge.send(p, new WrapperPlayServerDestroyEntities(all));
                }
            }
        }
        for (int id : all) {
            bridge.untarget(id);
        }
        ids.clear();
        viewers.clear();
    }

    @Override
    protected void updateLine(int index) {
        updateLine(index, false);
    }

    /** Re-sends line {@code index}; with {@code timed}, only to viewers within {@code updateRange}. */
    private void updateLine(int index, boolean timed) {
        if (index >= ids.size() || !bridge.ready()) {
            return;
        }
        int id = ids.get(index)[0];
        for (UUID uuid : viewers) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null && (!timed || inUpdateRange(p))) {
                bridge.send(p, new WrapperPlayServerEntityMetadata(id, List.of(content(index, p))));
            }
        }
    }

    @Override
    protected void autoRefresh() {
        if (!isSpawned()) {
            return;
        }
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i) instanceof HologramLine.Text t && dynamic(t.text())) {
                updateLine(i, true);
            }
        }
    }

    @Override
    protected void applyVisibility(Player player) {
        updateViewer(player);
    }

    @Override
    protected void tick(int now) {
        super.tick(now);
        if (now % 10 == 0) {
            updateViewers();
        }
    }

    @Override
    protected void forget(Player player) {
        viewers.remove(player.getUniqueId());
    }

    @Override
    protected boolean canClick(Player player, int line) {
        return viewers.contains(player.getUniqueId()) && super.canClick(player, line);
    }

    // ---- viewers ---------------------------------------------------------------------------

    private void updateViewers() {
        if (!bridge.ready()) {
            return;
        }
        viewers.removeIf(uuid -> Bukkit.getPlayer(uuid) == null);
        for (Player p : Bukkit.getOnlinePlayers()) {
            updateViewer(p);
        }
    }

    private void updateViewer(Player p) {
        if (!bridge.ready()) {
            return;
        }
        boolean should = canSee(p) && inRange(p);
        boolean is = viewers.contains(p.getUniqueId());
        if (should && !is) {
            viewers.add(p.getUniqueId());
            spawnFor(p);
        } else if (!should && is) {
            viewers.remove(p.getUniqueId());
            bridge.send(p, new WrapperPlayServerDestroyEntities(
                    ids.stream().flatMapToInt(java.util.Arrays::stream).toArray()));
        }
    }

    private boolean inRange(Player p) {
        Location at = p.getLocation();
        if (at.getWorld() != location.getWorld()) {
            return false;
        }
        double d = settings.viewDistance();
        return at.distanceSquared(location) <= d * d;
    }

    private void spawnFor(Player p) {
        double[] bottoms = bottoms();
        for (int i = 0; i < ids.size(); i++) {
            int[] line = ids.get(i);
            boolean item = lines.get(i) instanceof HologramLine.Item;
            double y = location.getY() + bottoms[i] + (item ? height(i) / 2 : 0);
            spawnEntity(p, line[0], item ? EntityTypes.ITEM_DISPLAY : EntityTypes.TEXT_DISPLAY, y);
            List<EntityData<?>> data = new ArrayList<>();
            float s = settings.scale();
            if (s != 1f) {
                data.add(new EntityData<>(SCALE, EntityDataTypes.VECTOR3F, new Vector3f(s, s, s)));
            }
            data.add(new EntityData<>(BILLBOARD, EntityDataTypes.BYTE, (byte) settings.billboard().ordinal()));
            data.add(new EntityData<>(VIEW_RANGE, EntityDataTypes.FLOAT, settings.viewDistance() / 64f));
            data.add(content(i, p));
            if (item) {
                data.add(new EntityData<>(ITEM_TRANSFORM, EntityDataTypes.BYTE,
                        (byte) ItemDisplay.ItemDisplayTransform.GROUND.ordinal()));
            } else {
                data.add(new EntityData<>(LINE_WIDTH, EntityDataTypes.INT, Integer.MAX_VALUE));
                if (settings.background() != null) {
                    data.add(new EntityData<>(BACKGROUND, EntityDataTypes.INT, settings.background().asARGB()));
                }
                data.add(new EntityData<>(TEXT_FLAGS, EntityDataTypes.BYTE, textFlags()));
            }
            bridge.send(p, new WrapperPlayServerEntityMetadata(line[0], data));

            if (line.length > 1) {
                spawnEntity(p, line[1], EntityTypes.INTERACTION, location.getY() + bottoms[i]);
                bridge.send(p, new WrapperPlayServerEntityMetadata(line[1], List.of(
                        new EntityData<>(INTERACTION_WIDTH, EntityDataTypes.FLOAT, settings.clickWidth()),
                        new EntityData<>(INTERACTION_HEIGHT, EntityDataTypes.FLOAT, (float) height(i)),
                        new EntityData<>(INTERACTION_RESPONSE, EntityDataTypes.BOOLEAN, true))));
            }
        }
    }

    private void spawnEntity(Player p, int id, EntityType type, double y) {
        bridge.send(p, new WrapperPlayServerSpawnEntity(id, Optional.of(UUID.randomUUID()), type,
                new Vector3d(location.getX(), y, location.getZ()), 0f, 0f, 0f, 0, Optional.empty()));
    }

    /** Text or item of a line, rendered for a viewer. */
    private EntityData<?> content(int index, Player viewer) {
        HologramLine line = lines.get(index);
        if (line instanceof HologramLine.Item item) {
            return new EntityData<>(ITEM, EntityDataTypes.ITEMSTACK, SpigotConversionUtil.fromBukkitItemStack(item.item()));
        }
        String json = GsonComponentSerializer.gson().serialize(render(((HologramLine.Text) line).text(), viewer));
        return new EntityData<>(TEXT, EntityDataTypes.COMPONENT, json);
    }

    private byte textFlags() {
        byte flags = 0;
        if (settings.shadow()) {
            flags |= FLAG_SHADOW;
        }
        if (settings.seeThrough()) {
            flags |= FLAG_SEE_THROUGH;
        }
        if (settings.background() == null) {
            flags |= FLAG_DEFAULT_BACKGROUND;
        }
        if (settings.alignment() == TextDisplay.TextAlignment.LEFT) {
            flags |= FLAG_ALIGN_LEFT;
        } else if (settings.alignment() == TextDisplay.TextAlignment.RIGHT) {
            flags |= FLAG_ALIGN_RIGHT;
        }
        return flags;
    }
}
