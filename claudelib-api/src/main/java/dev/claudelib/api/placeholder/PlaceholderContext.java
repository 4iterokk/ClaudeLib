package dev.claudelib.api.placeholder;

import dev.claudelib.api.menu.ViewContext;

/**
 * Context passed to a {@link PlaceholderProvider}.
 *
 * <pre>{@code
 * PlaceholderProvider p = (ctx, key) -> ctx.context().arg("target").orElse("-");
 * }</pre>
 */
public interface PlaceholderContext extends ViewContext {
}
