package dev.claudelib.api.requirement;

/**
 * Creates a {@link Requirement} from its YAML config when a menu is loaded. Throw
 * {@link RequirementConfigException} for bad config; it becomes a load error with file and line.
 *
 * <pre>{@code
 * api.requirements().register(this, "in queue", RequirementFactory.of(
 *         cfg -> ctx -> queue.contains(ctx.player())));
 * // YAML: { type: claudeduels:in queue }
 *
 * api.requirements().register(this, "min elo", RequirementFactory.of(cfg -> {
 *     int min = cfg.requireInt("elo");
 *     return ctx -> stats.elo(ctx.player()) >= min;
 * }));
 * }</pre>
 */
@FunctionalInterface
public interface RequirementFactory {

    /**
     * Creates the requirement.
     *
     * @param config the requirement's YAML keys
     * @return requirement
     * @throws RequirementConfigException on invalid config
     */
    Requirement create(RequirementConfig config);

    /**
     * Identity helper that makes lambdas read well.
     *
     * <pre>{@code RequirementFactory f = RequirementFactory.of(cfg -> ctx -> true); }</pre>
     *
     * @param factory factory
     * @return {@code factory}
     */
    static RequirementFactory of(RequirementFactory factory) {
        return factory;
    }
}
