package dev.claudelib.api.requirement;

/**
 * A condition evaluated for a viewer.
 *
 * <pre>{@code
 * Requirement vip = ctx -> ctx.player().hasPermission("duels.vip");
 * RequirementBlock block = RequirementBlock.builder().require("vip", vip).deny("[message] VIP only").build();
 * }</pre>
 */
@FunctionalInterface
public interface Requirement {

    /**
     * Tests the condition (main thread).
     *
     * @param ctx context
     * @return whether it passes
     */
    boolean test(RequirementContext ctx);

    /**
     * Inverted requirement.
     *
     * <pre>{@code Requirement notVip = vip.negate(); }</pre>
     *
     * @return negation
     */
    default Requirement negate() {
        return ctx -> !test(ctx);
    }
}
