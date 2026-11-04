package dev.claudelib.api.menu;

import dev.claudelib.api.item.PageEntry;
import java.util.Optional;
import org.bukkit.entity.Player;

/**
 * What is known while rendering a menu, testing a requirement or running an action.
 *
 * <pre>{@code
 * Requirement inArena = ctx -> ctx.context().find(Keys.ARENA).isPresent();
 * }</pre>
 */
public interface ViewContext {

    /** @return the viewer */
    Player player();

    /** @return the menu being opened or viewed */
    MenuDefinition menu();

    /** @return data passed on open */
    MenuContext context();

    /**
     * Live session; absent while the open requirement is being checked.
     *
     * <pre>{@code ctx.findSession().ifPresent(MenuSession::refresh); }</pre>
     *
     * @return the session
     */
    Optional<MenuSession> findSession();

    /**
     * Pagination entry being rendered or clicked, if any ({@code {item:<field>}}).
     *
     * <pre>{@code ctx.entry().flatMap(e -> e.field("name")); }</pre>
     *
     * @return entry
     */
    Optional<PageEntry> entry();

    /**
     * Resolves placeholders ({@code {player}}, {@code {arg:x}}, custom, PlaceholderAPI) to plain text.
     *
     * <pre>{@code String name = ctx.resolve("{arg:target}"); }</pre>
     *
     * @param text text with placeholders
     * @return resolved text (formatting not parsed)
     */
    String resolve(String text);
}
