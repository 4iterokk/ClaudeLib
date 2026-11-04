package dev.claudelib.api.menu;

import dev.claudelib.api.item.ItemTemplate;
import dev.claudelib.api.requirement.RequirementBlock;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable menu item. Build with {@link MenuItem#builder()} or load from YAML.
 *
 * <pre>{@code
 * MenuItemDefinition close = MenuItem.builder()
 *         .slot(49)
 *         .item(ItemTemplate.of(Material.BARRIER).name("<red>Close"))
 *         .actions("[close]")
 *         .build();
 * }</pre>
 *
 * @param key              item key (YAML map key)
 * @param slots            slots the item may occupy
 * @param priority         lower = higher priority; first visible item wins a slot
 * @param update           re-render on {@code update_interval}
 * @param item             item template
 * @param viewRequirement  decides visibility
 * @param clickRequirement checked before any click handler
 * @param handlers         per click kind handlers
 */
public record MenuItemDefinition(
        String key,
        List<Integer> slots,
        int priority,
        boolean update,
        ItemTemplate item,
        Optional<RequirementBlock> viewRequirement,
        Optional<RequirementBlock> clickRequirement,
        Map<ClickKind, ClickHandler> handlers) {

    public MenuItemDefinition {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(viewRequirement, "viewRequirement");
        Objects.requireNonNull(clickRequirement, "clickRequirement");
        slots = List.copyOf(slots);
        EnumMap<ClickKind, ClickHandler> copy = new EnumMap<>(ClickKind.class);
        copy.putAll(handlers);
        handlers = Collections.unmodifiableMap(copy);
    }

    /**
     * Handler to run for a click: the specific kind if it has actions, otherwise {@link ClickKind#ANY}.
     *
     * <pre>{@code item.handlerFor(ClickKind.LEFT).ifPresent(h -> ...); }</pre>
     *
     * @param kind specific click kind, or {@code null} for the fallback only
     * @return handler
     */
    public Optional<ClickHandler> handlerFor(ClickKind kind) {
        if (kind != null) {
            ClickHandler specific = handlers.get(kind);
            if (specific != null && !specific.actions().isEmpty()) {
                return Optional.of(specific);
            }
        }
        return Optional.ofNullable(handlers.get(ClickKind.ANY));
    }
}
