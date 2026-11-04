package dev.claudelib.api.action;

import java.util.Objects;

/**
 * An action line ({@code "[type] arguments"}) used from Java. Created by {@link ClickAction#of(String)}.
 *
 * <pre>{@code ClickAction a = new ScriptAction("[page] next"); }</pre>
 *
 * @param line the action line
 */
public record ScriptAction(String line) implements ClickAction {

    public ScriptAction {
        Objects.requireNonNull(line, "line");
    }

    @Override
    public void execute(ActionContext ctx) {
        ctx.run(line);
    }
}
