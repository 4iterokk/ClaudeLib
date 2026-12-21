package dev.claudelib.api;

import dev.claudelib.api.action.ActionRegistry;
import dev.claudelib.api.command.CommandService;
import dev.claudelib.api.file.FileUpdater;
import dev.claudelib.api.hologram.HologramService;
import dev.claudelib.api.item.ItemBuilders;
import dev.claudelib.api.item.ItemSourceRegistry;
import dev.claudelib.api.menu.MenuService;
import dev.claudelib.api.particle.ParticleService;
import dev.claudelib.api.placeholder.PlaceholderRegistry;
import dev.claudelib.api.requirement.RequirementRegistry;
import dev.claudelib.api.text.Colorizer;

/**
 * Root of the ClaudeLib API. Obtain it with {@link ClaudeLib#api()}.
 *
 * <pre>{@code
 * ClaudeLibApi api = ClaudeLib.api();
 * api.actions().register(this, "queue", ctx -> queue.join(ctx.player(), ctx.argument()));
 * }</pre>
 */
public interface ClaudeLibApi {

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
     * <pre>{@code player.sendMessage(ClaudeLib.api().colors().colorize("&#0098FFHello <bold>world")); }</pre>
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
     * ClaudeLib.api().particles().play(this, ParticlePresets.ban(), target.getLocation());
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
     * ClaudeLib.api().files().update(this, "config.yml");
     * reloadConfig();
     * }</pre>
     *
     * @return the file updater
     */
    FileUpdater files();

    /**
     * Builders for real items (kits, rewards, plugin items) with ClaudeLib colours, from code or a config section.
     *
     * <pre>{@code
     * ItemStack item = ClaudeLib.api().itemBuilders().of(Material.DIAMOND).name("<aqua>Gem").glow(true).build();
     * }</pre>
     *
     * @return the item builder factory
     */
    ItemBuilders itemBuilders();

    /**
     * Fluent command builder registration: subcommands, typed arguments, permissions, tab completion,
     * help and usage in one style for every plugin.
     *
     * <pre>{@code
     * ClaudeCommand.builder(this, "spawn").playerOnly().executes(ctx -> spawn(ctx.player())).register();
     * }</pre>
     *
     * @return the command service
     */
    CommandService commands();
}
