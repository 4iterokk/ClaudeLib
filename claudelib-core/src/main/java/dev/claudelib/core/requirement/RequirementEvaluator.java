package dev.claudelib.core.requirement;

import dev.claudelib.api.requirement.RequirementBlock;
import dev.claudelib.api.requirement.RequirementEntry;
import dev.claudelib.core.Core;
import dev.claudelib.core.Ctx;
import java.util.Optional;
import java.util.logging.Level;

/**
 * Evaluates {@link RequirementBlock}s.
 *
 * <ul>
 *   <li>Without {@code minimum_requirements}: every non-optional entry must pass. Evaluation stops
 *       at the first failing non-optional entry.</li>
 *   <li>With it: at least that many entries must pass ({@code stop_at_success} stops once reached).</li>
 *   <li>Entry success/deny actions and block deny actions only run when {@code runActions} is true
 *       (open and click requirements, not view requirements). An entry whose success actions
 *       abort (failed {@code [take_money]}) counts as failed.</li>
 * </ul>
 */
public final class RequirementEvaluator {

    private final Core core;

    public RequirementEvaluator(Core core) {
        this.core = core;
    }

    public boolean test(Optional<RequirementBlock> block, Ctx ctx, boolean runActions) {
        return block.isEmpty() || test(block.get(), ctx, runActions);
    }

    public boolean test(RequirementBlock block, Ctx ctx, boolean runActions) {
        Integer minimum = block.minimumRequirements().orElse(null);
        int passed = 0;
        boolean failed = false;
        for (RequirementEntry entry : block.entries()) {
            boolean ok = testOne(entry, ctx);
            if (ok && runActions) {
                ok = core.actions().runAll(entry.successActions(), ctx);
            }
            if (ok) {
                passed++;
                if (minimum != null && block.stopAtSuccess() && passed >= minimum) {
                    break;
                }
            } else {
                if (runActions) {
                    core.actions().runAll(entry.denyActions(), ctx);
                }
                if (minimum == null && !entry.optional()) {
                    failed = true;
                    break;
                }
            }
        }
        boolean result = minimum == null ? !failed : passed >= minimum;
        if (!result && runActions) {
            core.actions().runAll(block.denyActions(), ctx);
        }
        return result;
    }

    private boolean testOne(RequirementEntry entry, Ctx ctx) {
        try {
            return entry.requirement().test(ctx);
        } catch (RuntimeException e) {
            core.plugin().getLogger().log(Level.WARNING, "Requirement '" + entry.name() + "' in menu "
                    + ctx.menu().id() + " threw; treating it as failed", e);
            return false;
        }
    }
}
