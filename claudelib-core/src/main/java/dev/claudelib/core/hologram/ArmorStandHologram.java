package dev.claudelib.core.hologram;

import dev.claudelib.api.action.ActionScript;
import dev.claudelib.api.hologram.HologramDefinition;
import dev.claudelib.api.hologram.HologramLine;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.util.Vector;

/** {@code ARMOR_STAND}: invisible marker armor stands with custom names, floating item entities. */
final class ArmorStandHologram extends EntityHologram {

    /** A marker stand's name tag renders about this far above its position. */
    private static final double NAME_OFFSET = 0.45;

    ArmorStandHologram(HologramServiceImpl service, HologramDefinition def, ActionScript script) {
        super(service, def, script);
    }

    @Override
    protected float scale() {
        return 1f;
    }

    @Override
    protected List<Entity> spawnLine(int index, Location bottom) {
        HologramLine line = lines.get(index);
        if (line instanceof HologramLine.Item item) {
            Item drop = bottom.getWorld().dropItem(bottom, item.item(), e -> {
                prepare(e);
                e.setVelocity(new Vector());
                e.setPickupDelay(Integer.MAX_VALUE);
                e.setUnlimitedLifetime(true);
                e.setCanMobPickup(false);
                e.setCanPlayerPickup(false);
                e.setWillAge(false);
            });
            return List.of(drop);
        }
        String text = ((HologramLine.Text) line).text();
        ArmorStand stand = bottom.getWorld().spawn(bottom.clone().subtract(0, NAME_OFFSET, 0), ArmorStand.class, e -> {
            prepare(e);
            e.setMarker(true);
            e.setInvisible(true);
            e.setBasePlate(false);
            e.setCanTick(false);
            e.setDisabledSlots(org.bukkit.inventory.EquipmentSlot.values());
            e.customName(render(text, null));
            e.setCustomNameVisible(!text.isEmpty());
        });
        return List.of(stand);
    }

    @Override
    protected void updateLine(int index) {
        if (index >= entities.size()) {
            return;
        }
        HologramLine line = lines.get(index);
        Entity e = entities.get(index).get(0);
        if (line instanceof HologramLine.Item item && e instanceof Item drop) {
            drop.setItemStack(item.item());
        } else if (line instanceof HologramLine.Text text && e instanceof ArmorStand stand) {
            stand.customName(render(text.text(), null));
            stand.setCustomNameVisible(!text.text().isEmpty());
        }
    }
}
