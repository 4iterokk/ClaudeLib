package dev.claudelib.core.hologram;

import dev.claudelib.api.action.ActionScript;
import dev.claudelib.api.hologram.HologramDefinition;
import dev.claudelib.api.hologram.HologramLine;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

/** {@code DISPLAY}: one {@link TextDisplay} / {@link ItemDisplay} per line. */
final class DisplayHologram extends EntityHologram {

    DisplayHologram(HologramServiceImpl service, HologramDefinition def, ActionScript script) {
        super(service, def, script);
    }

    @Override
    protected List<Entity> spawnLine(int index, Location bottom) {
        HologramLine line = lines.get(index);
        if (line instanceof HologramLine.Item item) {
            Location center = bottom.clone().add(0, height(index) / 2, 0);
            return List.of(center.getWorld().spawn(center, ItemDisplay.class, e -> {
                prepareDisplay(e);
                e.setItemStack(item.item());
                e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GROUND);
            }));
        }
        String text = ((HologramLine.Text) line).text();
        return List.of(bottom.getWorld().spawn(bottom, TextDisplay.class, e -> {
            prepareDisplay(e);
            e.text(render(text, null));
            e.setLineWidth(Integer.MAX_VALUE);
            e.setShadowed(settings.shadow());
            e.setSeeThrough(settings.seeThrough());
            e.setAlignment(settings.alignment());
            if (settings.background() != null) {
                e.setBackgroundColor(settings.background());
            } else {
                e.setDefaultBackground(true);
            }
        }));
    }

    private void prepareDisplay(Display e) {
        prepare(e);
        e.setBillboard(settings.billboard());
        e.setViewRange(settings.viewDistance() / 64f);
        float s = settings.scale();
        if (s != 1f) {
            e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(),
                    new Vector3f(s, s, s), new AxisAngle4f()));
        }
    }

    @Override
    protected void updateLine(int index) {
        if (index >= entities.size()) {
            return;
        }
        HologramLine line = lines.get(index);
        Entity e = entities.get(index).get(0);
        if (line instanceof HologramLine.Item item && e instanceof ItemDisplay display) {
            display.setItemStack(item.item());
        } else if (line instanceof HologramLine.Text text && e instanceof TextDisplay display) {
            display.text(render(text.text(), null));
        }
    }
}
