package dev.claudelib.api.requirement;

import dev.claudelib.api.action.ClickAction;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A requirement block ({@code view_requirement}, {@code click_requirement}, {@code open_requirement}).
 * Without {@code minimumRequirements} every non-optional entry must pass; with it, at least that many
 * entries must pass.
 *
 * <pre>{@code
 * RequirementBlock block = RequirementBlock.builder()
 *         .require("vip", ctx -> ctx.player().hasPermission("duels.vip"))
 *         .deny("[message] <red>VIP only")
 *         .build();
 * }</pre>
 *
 * @param entries             requirements in order
 * @param minimumRequirements {@code minimum_requirements}
 * @param stopAtSuccess       stop evaluating once the minimum is reached
 * @param denyActions         block-level {@code deny_commands}, run when the block fails
 */
public record RequirementBlock(List<RequirementEntry> entries, Optional<Integer> minimumRequirements,
                               boolean stopAtSuccess, List<ClickAction> denyActions) {

    public RequirementBlock {
        entries = List.copyOf(entries);
        Objects.requireNonNull(minimumRequirements, "minimumRequirements");
        denyActions = List.copyOf(denyActions);
    }

    /**
     * Block with a single requirement.
     *
     * <pre>{@code RequirementBlock.of(ctx -> ctx.player().isOp()); }</pre>
     *
     * @param requirement condition
     * @return block
     */
    public static RequirementBlock of(Requirement requirement) {
        return builder().require("requirement", requirement).build();
    }

    /**
     * New builder.
     *
     * <pre>{@code RequirementBlock.builder().require("a", reqA).minimum(1).build(); }</pre>
     *
     * @return builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Builder for {@link RequirementBlock}.
     *
     * <pre>{@code RequirementBlock.builder().require("x", req).deny("[close]").build(); }</pre>
     */
    public static final class Builder {
        private final List<RequirementEntry> entries = new ArrayList<>();
        private Integer minimum;
        private boolean stopAtSuccess;
        private final List<ClickAction> deny = new ArrayList<>();

        private Builder() {
        }

        /** @param name name @param requirement condition @return this */
        public Builder require(String name, Requirement requirement) {
            entries.add(RequirementEntry.of(name, requirement));
            return this;
        }

        /** @param entry full entry @return this */
        public Builder require(RequirementEntry entry) {
            entries.add(Objects.requireNonNull(entry, "entry"));
            return this;
        }

        /** @param minimum {@code minimum_requirements} @return this */
        public Builder minimum(int minimum) {
            this.minimum = minimum;
            return this;
        }

        /** @param stop {@code stop_at_success} @return this */
        public Builder stopAtSuccess(boolean stop) {
            this.stopAtSuccess = stop;
            return this;
        }

        /** @param lines block deny action lines @return this */
        public Builder deny(String... lines) {
            Arrays.stream(lines).map(ClickAction::of).forEach(deny::add);
            return this;
        }

        /** @param action block deny action @return this */
        public Builder deny(ClickAction action) {
            deny.add(Objects.requireNonNull(action, "action"));
            return this;
        }

        /** @return the block */
        public RequirementBlock build() {
            return new RequirementBlock(entries, Optional.ofNullable(minimum), stopAtSuccess, deny);
        }
    }
}
