package dev.trellis.api.placeholder;

import dev.trellis.api.menu.ViewContext;

/**
 * Context passed to a {@link PlaceholderProvider}.
 *
 * <pre>{@code
 * PlaceholderProvider p = (ctx, key) -> ctx.context().arg("target").orElse("-");
 * }</pre>
 */
public interface PlaceholderContext extends ViewContext {
}
