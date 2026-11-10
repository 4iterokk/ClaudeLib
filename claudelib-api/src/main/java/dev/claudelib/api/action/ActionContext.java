package dev.claudelib.api.action;

import dev.claudelib.api.menu.ClickKind;
import dev.claudelib.api.menu.MenuSession;
import dev.claudelib.api.menu.ViewContext;
import java.util.Optional;
import java.util.OptionalInt;
import net.kyori.adventure.text.Component;

/**
 * Context of a running {@link ClickAction}.
 *
 * <pre>{@code
 * api.actions().register(this, "queue", ctx -> queue.join(ctx.player(), ctx.argument()));
 * // YAML: "[claudeduels:queue] ranked"  -> ctx.argument() == "ranked"
 * }</pre>
 */
public interface ActionContext extends ViewContext {

    /**
     * Arguments of the current action line with placeholders resolved
     * ({@code "ranked"} for {@code "[claudeduels:queue] ranked"}); empty string for lambdas.
     *
     * @return argument text
     */
    String argument();

    /**
     * Parsed arguments: positional text and {@code -flag:value} flags. For an {@link ActionType}
     * with declared flags, flags were split off before placeholder resolution and aliases are mapped
     * to canonical names; otherwise every flag-shaped token in {@link #argument()} is parsed leniently.
     *
     * <pre>{@code
     * // "[claudeduels:heal] 10 -silent"
     * double amount = ctx.args().word(0).flatMap(ActionArgs::parseDouble).orElse(20.0);
     * boolean silent = ctx.args().has("silent");
     * }</pre>
     *
     * @return arguments
     */
    default ActionArgs args() {
        return ActionArgs.parse(argument());
    }

    /**
     * Formats text for this viewer: placeholders (values escaped), then MiniMessage or legacy {@code &}
     * codes per the menu's {@code text_format}.
     *
     * <pre>{@code ctx.player().sendMessage(ctx.text("<green>Hello {player}")); }</pre>
     *
     * @param template text template
     * @return component
     */
    Component text(String template);

    /**
     * The open session.
     *
     * <pre>{@code ctx.session().close(); }</pre>
     *
     * @return session
     * @throws IllegalStateException if no session exists (e.g. open requirement deny actions)
     */
    default MenuSession session() {
        return findSession().orElseThrow(() -> new IllegalStateException("No open menu session"));
    }

    /** @return the specific click kind, if this runs for a click */
    Optional<ClickKind> clickKind();

    /** @return clicked raw slot, if this runs for a click */
    OptionalInt slot();

    /**
     * Runs an action line in this context.
     *
     * <pre>{@code ctx.run("[message] <green>Done"); }</pre>
     *
     * @param line action line
     */
    void run(String line);
}
