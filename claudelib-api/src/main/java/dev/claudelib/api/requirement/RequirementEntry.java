package dev.claudelib.api.requirement;

import dev.claudelib.api.action.ClickAction;
import java.util.List;
import java.util.Objects;

/**
 * One named requirement inside a {@link RequirementBlock}.
 *
 * <pre>{@code
 * RequirementEntry e = RequirementEntry.of("vip", ctx -> ctx.player().hasPermission("vip"));
 * }</pre>
 *
 * @param name           name (YAML key)
 * @param requirement    the condition
 * @param optional       a failing optional entry does not fail the block (still counts for {@code minimum_requirements})
 * @param successActions run when it passes ({@code success_commands})
 * @param denyActions    run when it fails ({@code deny_commands})
 */
public record RequirementEntry(String name, Requirement requirement, boolean optional,
                               List<ClickAction> successActions, List<ClickAction> denyActions) {

    public RequirementEntry {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(requirement, "requirement");
        successActions = List.copyOf(successActions);
        denyActions = List.copyOf(denyActions);
    }

    /**
     * Required entry without actions.
     *
     * <pre>{@code RequirementEntry.of("perm", ctx -> ctx.player().isOp()); }</pre>
     *
     * @param name        name
     * @param requirement condition
     * @return entry
     */
    public static RequirementEntry of(String name, Requirement requirement) {
        return new RequirementEntry(name, requirement, false, List.of(), List.of());
    }
}
