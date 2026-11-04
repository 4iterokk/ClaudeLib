package dev.claudelib.api.action;

import java.util.Arrays;
import java.util.List;

/**
 * Something that happens when a menu item is clicked, a menu opens/closes, or a requirement
 * passes/fails. Either a Java lambda or an action line such as {@code "[message] Hi"}.
 *
 * <pre>{@code
 * ClickAction greet = ctx -> ctx.player().sendMessage("Hi " + ctx.player().getName());
 * ClickAction close = ClickAction.of("[close]");
 * }</pre>
 */
@FunctionalInterface
public interface ClickAction {

    /**
     * Runs the action on the main thread.
     *
     * @param ctx action context
     */
    void execute(ActionContext ctx);

    /**
     * Action from an action line, e.g. {@code "<delay=20> [message] <green>Hello {player}"}.
     * The line is parsed when the menu is registered; problems are logged.
     *
     * <pre>{@code ClickAction a = ClickAction.of("[console] give {player} diamond 1"); }</pre>
     *
     * @param line action line
     * @return action
     */
    static ClickAction of(String line) {
        return new ScriptAction(line);
    }

    /**
     * Several action lines.
     *
     * <pre>{@code List<ClickAction> list = ClickAction.lines("[close]", "[message] Bye"); }</pre>
     *
     * @param lines action lines
     * @return actions
     */
    static List<ClickAction> lines(String... lines) {
        return Arrays.stream(lines).map(ClickAction::of).toList();
    }
}
