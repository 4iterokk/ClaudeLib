package dev.claudelib.api.text;

import dev.claudelib.api.menu.TextFormat;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * Fast colour/format parsing for any text, usable outside menus (chat, scoreboards, item names...).
 * Obtain it with {@code ClaudeLib.api().colors()}.
 *
 * <p>Supported formats, freely mixed in one string (with {@link TextFormat#AUTO}):
 * <ul>
 *   <li>MiniMessage: {@code <red>}, {@code <#0098FF>}, {@code <gradient:#ff5555:#ffaa00>}, {@code <bold>}...</li>
 *   <li>Legacy codes with {@code &} or {@code §}: {@code &a}, {@code &l}, {@code &r}...</li>
 *   <li>Hex: {@code &#0098FF}, {@code §#0098FF}</li>
 *   <li>Bukkit hex: {@code §x§0§0§9§8§F§F}, {@code &x&0&0&9&8&F&F}</li>
 * </ul>
 * A legacy colour resets the legacy decorations before it (like vanilla), but never closes
 * MiniMessage tags. Results of static text are cached, so calling this every tick is cheap.
 *
 * <pre>{@code
 * Colorizer colors = ClaudeLib.api().colors();
 * player.sendMessage(colors.colorize("&#0098FFBlue &lbold <gradient:red:gold>and gradient"));
 * meta.displayName(colors.colorizeItem("&6Sword"));            // italic disabled
 * scoreboard.setDisplayName(colors.legacy("<#0098FF>Score"));  // "§x§0§0§9§8§f§fScore"
 * }</pre>
 */
public interface Colorizer {

    /**
     * Parses text with {@link TextFormat#AUTO} (all formats mixed).
     *
     * <pre>{@code Component c = colors.colorize("&aHello <#0098FF>world"); }</pre>
     *
     * @param text text, {@code null} is treated as empty
     * @return the component
     */
    Component colorize(String text);

    /**
     * Parses text with an explicit format. {@link TextFormat#MINIMESSAGE} ignores legacy codes,
     * {@link TextFormat#LEGACY} treats {@code <...>} literally.
     *
     * <pre>{@code Component c = colors.colorize("&cUse <name>", TextFormat.LEGACY); }</pre>
     *
     * @param text   text
     * @param format format
     * @return the component
     */
    Component colorize(String text, TextFormat format);

    /**
     * Parses text, resolving PlaceholderAPI {@code %...%} placeholders for {@code player} first (if
     * PlaceholderAPI is installed). Placeholder values cannot inject MiniMessage tags; their legacy
     * colours are kept.
     *
     * <pre>{@code player.sendMessage(colors.colorize(player, "&7Balance: &a%vault_eco_balance%")); }</pre>
     *
     * @param player viewer for PlaceholderAPI
     * @param text   text
     * @return the component
     */
    Component colorize(Player player, String text);

    /**
     * Parses every line with {@link TextFormat#AUTO}.
     *
     * <pre>{@code List<Component> lines = colors.colorize(List.of("&aOne", "<red>Two")); }</pre>
     *
     * @param lines lines
     * @return components, same order
     */
    List<Component> colorize(List<String> lines);

    /**
     * Like {@link #colorize(String)} but italic is disabled unless the text sets it — for item names and lore.
     *
     * <pre>{@code meta.displayName(colors.colorizeItem("&6Legendary Sword")); }</pre>
     *
     * @param text text
     * @return the component
     */
    Component colorizeItem(String text);

    /**
     * {@link #colorizeItem(String)} for every line; a line containing {@code \n} becomes several lines.
     *
     * <pre>{@code meta.lore(colors.colorizeLore(List.of("&7Damage: &c10", "&8Rare"))); }</pre>
     *
     * @param lines lore lines
     * @return lore components
     */
    List<Component> colorizeLore(List<String> lines);

    /**
     * Converts all legacy / hex codes in {@code text} to MiniMessage tags; existing MiniMessage is kept.
     *
     * <pre>{@code colors.toMiniMessage("&a&lHi &#0098FFthere"); // "<green><bold>Hi </bold></green><#0098ff>there" }</pre>
     *
     * @param text text
     * @return MiniMessage source
     */
    String toMiniMessage(String text);

    /**
     * Parses text (all formats) and serializes it to a {@code §}-coded string with {@code §x} hex colours,
     * for APIs that only accept legacy strings.
     *
     * <pre>{@code objective.setDisplayName(colors.legacy("<gradient:red:gold>Stats")); }</pre>
     *
     * @param text text
     * @return legacy section-sign string
     */
    String legacy(String text);

    /**
     * Serializes a component to a {@code §}-coded string with {@code §x} hex colours.
     *
     * <pre>{@code String s = colors.legacy(player.displayName()); }</pre>
     *
     * @param component component
     * @return legacy section-sign string
     */
    String legacy(Component component);

    /**
     * Removes every colour / format code and MiniMessage tag, returning plain text.
     *
     * <pre>{@code colors.strip("&aHello <bold>world"); // "Hello world" }</pre>
     *
     * @param text text
     * @return plain text
     */
    String strip(String text);
}
