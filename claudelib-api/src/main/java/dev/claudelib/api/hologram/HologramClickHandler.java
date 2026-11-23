package dev.claudelib.api.hologram;

/**
 * Called on the main thread when a player clicks a hologram.
 *
 * <pre>{@code
 * Hologram.builder(this, "npc").location(loc).line("<green>Click me")
 *         .onClick(click -> click.player().sendMessage("You clicked line " + click.line()))
 *         .spawn();
 * }</pre>
 */
@FunctionalInterface
public interface HologramClickHandler {

    /**
     * Handles a click.
     *
     * @param click click data
     */
    void onClick(HologramClick click);
}
