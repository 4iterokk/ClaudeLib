package dev.claudelib.api.item;

import dev.claudelib.api.menu.ViewContext;
import java.util.List;

/**
 * Supplies the entries of a paginated menu. Called on the main thread when the menu opens,
 * changes page or refreshes; keep it fast (no blocking I/O).
 *
 * <pre>{@code
 * api.items().registerSource(this, "kits", ctx -> kits.all().stream()
 *         .map(kit -> PageEntry.of(kit.icon()).field("name", kit.name()))
 *         .toList());
 * // YAML: pagination: { slots: "10-16", source: claudeduels:kits }
 * }</pre>
 */
@FunctionalInterface
public interface ItemSource {

    /**
     * Returns all entries (ClaudeLib slices them into pages).
     *
     * @param ctx viewer context
     * @return entries
     */
    List<PageEntry> entries(ViewContext ctx);
}
