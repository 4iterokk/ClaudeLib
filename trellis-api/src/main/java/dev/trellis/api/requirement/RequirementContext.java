package dev.trellis.api.requirement;

import dev.trellis.api.menu.ViewContext;

/**
 * Context of a {@link Requirement} test. {@link #findSession()} is empty for {@code open_requirement}.
 *
 * <pre>{@code
 * Requirement hasTarget = ctx -> ctx.context().arg("target").isPresent();
 * }</pre>
 */
public interface RequirementContext extends ViewContext {
}
