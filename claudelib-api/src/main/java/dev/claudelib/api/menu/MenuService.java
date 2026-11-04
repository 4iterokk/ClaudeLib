package dev.claudelib.api.menu;

import java.nio.file.Path;
import java.util.Collection;
import java.util.Optional;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Loads, registers, opens and closes menus. Obtain with {@code ClaudeLib.api().menus()}.
 *
 * <pre>{@code
 * MenuService menus = ClaudeLib.api().menus();
 * LoadResult result = menus.loadDirectory(this, getDataFolder().toPath().resolve("menus"));
 * menus.open(player, MenuId.of(this, "kits"));
 * }</pre>
 *
 * Menus are owned by a plugin. When that plugin disables, its menus are unregistered and their
 * sessions closed automatically.
 */
public interface MenuService {

    /**
     * Loads every {@code *.yml} in {@code directory} (recursively) and registers the valid menus.
     * The directory is remembered for {@link #reload(Plugin)} and {@code /claudelib reload}.
     * Never throws on bad YAML; problems are returned as {@link ConfigError}s.
     *
     * <pre>{@code
     * saveResource("menus/kits.yml", false);
     * LoadResult r = menus.loadDirectory(this, getDataFolder().toPath().resolve("menus"));
     * r.errors().forEach(e -> getLogger().warning(e.toString()));
     * }</pre>
     *
     * @param owner     owning plugin
     * @param directory menu folder
     * @return loaded ids and errors
     */
    LoadResult loadDirectory(Plugin owner, Path directory);

    /**
     * Loads and registers a single YAML file.
     *
     * <pre>{@code menus.loadFile(this, getDataFolder().toPath().resolve("menus/kits.yml")); }</pre>
     *
     * @param owner owning plugin
     * @param file  YAML file
     * @return loaded id and errors
     */
    LoadResult loadFile(Plugin owner, Path file);

    /**
     * Parses a file and reports problems without registering anything.
     *
     * <pre>{@code menus.validate(this, file).errors().forEach(System.out::println); }</pre>
     *
     * @param owner owning plugin (namespace for the id)
     * @param file  YAML file
     * @return the would-be id and errors
     */
    LoadResult validate(Plugin owner, Path file);

    /**
     * Registers (or replaces) a menu and its {@code open_command}s.
     *
     * <pre>{@code menus.register(Menu.builder(this, "confirm").title("Sure?").build()); }</pre>
     *
     * @param menu definition
     */
    void register(MenuDefinition menu);

    /**
     * Unregisters a menu and closes its sessions.
     *
     * <pre>{@code menus.unregister(MenuId.of(this, "confirm")); }</pre>
     *
     * @param id menu id
     * @return whether it was registered
     */
    boolean unregister(MenuId id);

    /**
     * Finds a menu.
     *
     * <pre>{@code menus.find(id).ifPresent(def -> ...); }</pre>
     *
     * @param id id
     * @return the definition
     */
    Optional<MenuDefinition> find(MenuId id);

    /**
     * Gets a menu.
     *
     * <pre>{@code MenuDefinition def = menus.get(id); }</pre>
     *
     * @param id id
     * @return the definition
     * @throws MenuNotFoundException if not registered
     */
    MenuDefinition get(MenuId id);

    /** @return all registered menus */
    Collection<MenuDefinition> menus();

    /**
     * Menus owned by a plugin.
     *
     * <pre>{@code menus.menus(this).size(); }</pre>
     *
     * @param owner plugin
     * @return its menus
     */
    Collection<MenuDefinition> menus(Plugin owner);

    /**
     * Opens a registered menu with an empty context.
     *
     * <pre>{@code menus.open(player, MenuId.of(this, "kits")); }</pre>
     *
     * @param player viewer
     * @param id     menu id
     * @return outcome
     * @throws MenuNotFoundException if not registered
     */
    OpenResult open(Player player, MenuId id);

    /**
     * Opens a registered menu.
     *
     * <pre>{@code
     * menus.open(player, MenuId.of(this, "kits"),
     *         MenuContext.builder().arg("target", target.getName()).build());
     * }</pre>
     *
     * @param player  viewer
     * @param id      menu id
     * @param context data for placeholders and handlers
     * @return outcome
     * @throws MenuNotFoundException if not registered
     */
    OpenResult open(Player player, MenuId id, MenuContext context);

    /**
     * Opens a menu definition directly, registered or not.
     *
     * <pre>{@code menus.open(player, Menu.builder(this, "tmp").title("Hi").build(), MenuContext.empty()); }</pre>
     *
     * @param player  viewer
     * @param menu    definition
     * @param context data
     * @return outcome
     */
    OpenResult open(Player player, MenuDefinition menu, MenuContext context);

    /**
     * The player's open menu.
     *
     * <pre>{@code menus.session(player).ifPresent(MenuSession::refresh); }</pre>
     *
     * @param player player
     * @return session
     */
    Optional<MenuSession> session(Player player);

    /**
     * Closes the player's menu if one is open.
     *
     * <pre>{@code menus.close(player); }</pre>
     *
     * @param player player
     */
    void close(Player player);

    /**
     * Re-renders every open session of a menu (e.g. after your data changed).
     *
     * <pre>{@code menus.refreshAll(MenuId.of(this, "leaderboard")); }</pre>
     *
     * @param id menu id
     */
    void refreshAll(MenuId id);

    /**
     * Reloads every directory previously loaded by {@code owner} via {@link #loadDirectory}.
     *
     * <pre>{@code LoadResult r = menus.reload(this); }</pre>
     *
     * @param owner plugin
     * @return reload result
     */
    LoadResult reload(Plugin owner);
}
