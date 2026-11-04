package dev.claudelib.api.action;

import dev.claudelib.api.menu.ClickKind;
import dev.claudelib.api.menu.MenuSession;
import dev.claudelib.api.menu.ViewContext;
import java.util.Optional;
import java.util.OptionalInt;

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
