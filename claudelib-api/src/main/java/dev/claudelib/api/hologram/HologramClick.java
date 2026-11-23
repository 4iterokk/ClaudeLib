package dev.claudelib.api.hologram;

import dev.claudelib.api.menu.ClickKind;
import org.bukkit.entity.Player;

/**
 * A click on a hologram.
 *
 * <pre>{@code
 * .onClick(click -> {
 *     if (click.kind() == ClickKind.RIGHT) {
 *         click.hologram().setLine(0, "<green>Clicked by " + click.player().getName());
 *     }
 * })
 * }</pre>
 *
 * @param player   who clicked
 * @param hologram the hologram
 * @param line     index of the clicked line
 * @param kind     {@link ClickKind#LEFT}, {@link ClickKind#RIGHT}, {@link ClickKind#SHIFT_LEFT} or {@link ClickKind#SHIFT_RIGHT}
 */
public record HologramClick(Player player, Hologram hologram, int line, ClickKind kind) {
}
