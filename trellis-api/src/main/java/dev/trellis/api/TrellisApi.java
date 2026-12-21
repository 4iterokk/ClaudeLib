package dev.trellis.api;

import dev.trellis.api.action.ActionRegistry;
import dev.trellis.api.command.CommandService;
import dev.trellis.api.file.FileUpdater;
import dev.trellis.api.hologram.HologramService;
import dev.trellis.api.item.ItemSourceRegistry;
import dev.trellis.api.menu.MenuService;
import dev.trellis.api.particle.ParticleService;
import dev.trellis.api.placeholder.PlaceholderRegistry;
import dev.trellis.api.requirement.RequirementRegistry;
import dev.trellis.api.text.Colorizer;

/**
 * Root of the Trellis API. Obtain it with {@link Trellis#api()}.
 *
 * <pre>{@code
 * TrellisApi api = Trellis.api();
 * api.actions().register(this, "queue", ctx -> queue.join(ctx.player(), ctx.argument()));
 * }</pre>
 */
public interface TrellisApi {

    /** @return menu loading, registration and opening */
    MenuService menus();

    /** @return click action registry ({@code [type] args} lines) */
    ActionRegistry actions();

    /** @return requirement type registry */
    RequirementRegistry requirements();

    /** @return {@code {namespace:key}} placeholder registry */
    PlaceholderRegistry placeholders();

    /** @return pagination item source registry */
    ItemSourceRegistry items();

    /**
     * Colour parsing for any text: MiniMessage, {@code &a}, {@code &#0098FF}, {@code §x§0§0§9§8§F§F},
     * {@code &x&0&0&9&8&F&F} and {@code <#0098FF>}, mixed freely.
     *
     * <pre>{@code player.sendMessage(Trellis.api().colors().colorize("&#0098FFHello <bold>world")); }</pre>
     *
     * @return the colorizer
     */
    Colorizer colors();

    /**
     * Holograms with three backends: armor stands, display entities or client-side packets (packetevents).
     *
     * <pre>{@code
     * Hologram holo = Hologram.builder(this, "spawn").type(HologramType.DISPLAY).location(loc).line("<gold>Spawn").spawn();
     * }</pre>
     *
     * @return the hologram service
     */
    HologramService holograms();

    /**
     * Particle effects, shapes and animations with a Bukkit backend and a lightweight async packet
     * backend (packetevents).
     *
     * <pre>{@code
     * Trellis.api().particles().play(this, ParticlePresets.ban(), target.getLocation());
     * }</pre>
     *
     * @return the particle service
     */
    ParticleService particles();

    /**
     * Keeps YAML files in a plugin's data folder up to date with the jar copies: missing keys (and their
     * comments) are added, user values are never changed.
     *
     * <pre>{@code
     * Trellis.api().files().update(this, "config.yml");
     * reloadConfig();
     * }</pre>
     *
     * @return the file updater
     */
    FileUpdater files();

    /**
     * Fluent command builder registration: subcommands, typed arguments, permissions, tab completion,
     * help and usage in one style for every plugin.
     *
     * <pre>{@code
     * TrellisCommand.builder(this, "spawn").playerOnly().executes(ctx -> spawn(ctx.player())).register();
     * }</pre>
     *
     * @return the command service
     */
    CommandService commands();
}
