package dev.claudelib.api.menu;

import dev.claudelib.api.item.ItemSource;
import dev.claudelib.api.item.ItemTemplate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Pagination block: which slots receive {@link ItemSource} entries.
 *
 * <pre>{@code
 * Menu.builder(this, "kits").pagination(PaginationSettings.of("10-16,19-25", "claudeduels:kits"));
 * Menu.builder(this, "list").pagination(PaginationSettings.of("0-44", ctx -> entries));
 * }</pre>
 *
 * @param slots         slots filled with entries, in order
 * @param sourceKey     registered source key {@code plugin:key}, or empty when {@code inlineSource} is set
 * @param inlineSource  source given directly from Java
 * @param emptyItem     shown in unused pagination slots
 * @param entryTemplate item with {@code material: source}: its name/lore/actions are applied to every entry
 */
public record PaginationSettings(
        List<Integer> slots,
        Optional<String> sourceKey,
        Optional<ItemSource> inlineSource,
        Optional<ItemTemplate> emptyItem,
        Optional<MenuItemDefinition> entryTemplate) {

    public PaginationSettings {
        slots = List.copyOf(slots);
        Objects.requireNonNull(sourceKey, "sourceKey");
        Objects.requireNonNull(inlineSource, "inlineSource");
        Objects.requireNonNull(emptyItem, "emptyItem");
        Objects.requireNonNull(entryTemplate, "entryTemplate");
        if (sourceKey.isEmpty() && inlineSource.isEmpty()) {
            throw new IllegalArgumentException("Pagination needs a source");
        }
        if (slots.isEmpty()) {
            throw new IllegalArgumentException("Pagination needs at least one slot");
        }
    }

    /**
     * Pagination over a registered source.
     *
     * <pre>{@code PaginationSettings.of("10-16", "claudeduels:kits"); }</pre>
     *
     * @param slots     slot spec
     * @param sourceKey {@code plugin:key}
     * @return settings
     */
    public static PaginationSettings of(String slots, String sourceKey) {
        return new PaginationSettings(Slots.parse(slots), Optional.of(sourceKey), Optional.empty(),
                Optional.empty(), Optional.empty());
    }

    /**
     * Pagination over an inline source.
     *
     * <pre>{@code PaginationSettings.of("0-44", ctx -> List.of(PageEntry.of(Material.STONE))); }</pre>
     *
     * @param slots  slot spec
     * @param source source
     * @return settings
     */
    public static PaginationSettings of(String slots, ItemSource source) {
        return new PaginationSettings(Slots.parse(slots), Optional.empty(), Optional.of(source),
                Optional.empty(), Optional.empty());
    }

    /**
     * Copy with an item for unused pagination slots.
     *
     * <pre>{@code settings.withEmptyItem(ItemTemplate.of(Material.GRAY_DYE).name(" ")); }</pre>
     *
     * @param empty template
     * @return copy
     */
    public PaginationSettings withEmptyItem(ItemTemplate empty) {
        return new PaginationSettings(slots, sourceKey, inlineSource, Optional.of(empty), entryTemplate);
    }

    /**
     * Copy with an entry template (name/lore/actions applied to each entry).
     *
     * <pre>{@code settings.withEntryTemplate(MenuItem.builder().item(ItemTemplate.source().lore("{item:desc}")).build()); }</pre>
     *
     * @param template template item
     * @return copy
     */
    public PaginationSettings withEntryTemplate(MenuItemDefinition template) {
        return new PaginationSettings(slots, sourceKey, inlineSource, emptyItem, Optional.of(template));
    }
}
