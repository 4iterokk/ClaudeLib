package dev.claudelib.core.action;

import dev.claudelib.api.action.ActionArgs;
import dev.claudelib.api.action.ActionContext;
import dev.claudelib.api.action.ActionType;
import dev.claudelib.api.action.ClickAction;
import dev.claudelib.core.Ctx;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;

/** A parsed {@code <modifiers> [key] args} line. The handler is looked up at execution time. */
public final class CompiledAction implements ClickAction {

    private final ActionRegistryImpl registry;
    private final String line;
    private final String key;
    private final String args;
    private final int delay;
    private final int chance;
    private final List<String> warnings;
    private volatile ActionType splitFor;
    private volatile ActionArgs split;

    CompiledAction(ActionRegistryImpl registry, String line, String key, String args, int delay, int chance,
                   List<String> warnings) {
        this.registry = registry;
        this.line = line;
        this.key = key;
        this.args = args;
        this.delay = delay;
        this.chance = chance;
        this.warnings = List.copyOf(warnings);
    }

    /** @return non-fatal problems found while parsing (unknown flags) */
    public List<String> warnings() {
        return warnings;
    }

    /** Raw (unresolved) arguments split by {@code type}'s flags; cached per type instance. */
    ActionArgs split(ActionType type) {
        ActionArgs s = split;
        if (s == null || splitFor != type) {
            s = type.split(args);
            split = s;
            splitFor = type;
        }
        return s;
    }

    public String line() {
        return line;
    }

    public String key() {
        return key;
    }

    public String args() {
        return args;
    }

    public int delay() {
        return delay;
    }

    public int chance() {
        return chance;
    }

    public boolean isKnown() {
        return registry.find(key).isPresent();
    }

    @Override
    public void execute(ActionContext context) {
        if (!(context instanceof Ctx ctx)) {
            throw new IllegalArgumentException("Foreign ActionContext implementation");
        }
        if (chance < 100 && ThreadLocalRandom.current().nextInt(100) >= chance) {
            return;
        }
        if (delay > 0) {
            Bukkit.getScheduler().runTaskLater(registry.core().plugin(), () -> {
                if (ctx.player().isOnline()) {
                    safeRun(ctx);
                }
            }, delay);
        } else {
            registry.execute(this, ctx);
        }
    }

    private void safeRun(Ctx ctx) {
        try {
            registry.execute(this, ctx);
        } catch (ActionAbortException e) {
            registry.aborted(line, ctx, e);
        } catch (RuntimeException e) {
            registry.core().plugin().getLogger().log(java.util.logging.Level.WARNING,
                    "Delayed action '" + line + "' failed", e);
        }
    }

    @Override
    public String toString() {
        return line;
    }
}
