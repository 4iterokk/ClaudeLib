package dev.claudelib.api;

import dev.claudelib.api.action.ActionRegistry;
import dev.claudelib.api.item.ItemSourceRegistry;
import dev.claudelib.api.menu.MenuService;
import dev.claudelib.api.placeholder.PlaceholderRegistry;
import dev.claudelib.api.requirement.RequirementRegistry;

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
}
