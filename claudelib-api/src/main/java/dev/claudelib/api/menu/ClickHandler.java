package dev.claudelib.api.menu;

import dev.claudelib.api.action.ClickAction;
import dev.claudelib.api.requirement.RequirementBlock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Requirement + actions for one {@link ClickKind} of an item
 * (e.g. {@code left_click_requirement} + {@code left_click_commands}).
 *
 * <pre>{@code ClickHandler h = new ClickHandler(Optional.empty(), List.of(ClickAction.of("[close]"))); }</pre>
 *
 * @param requirement checked before the actions run
 * @param actions     actions run in order
 */
public record ClickHandler(Optional<RequirementBlock> requirement, List<ClickAction> actions) {

    public ClickHandler {
        Objects.requireNonNull(requirement, "requirement");
        actions = List.copyOf(actions);
    }
}
