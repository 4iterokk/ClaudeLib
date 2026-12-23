package dev.claudelib.api.item;

import dev.claudelib.api.action.ClickAction;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * One entry of a paginated list, supplied by an {@link ItemSource}. Immutable; {@link #field} and
 * {@link #onClick(ClickAction)} return copies.
 *
 * <pre>{@code
 * PageEntry entry = PageEntry.of(kit.icon())
 *         .field("name", kit.name())               // {item:name}
 *         .onClick(c -> kits.select(c.player(), kit));
 * }</pre>
 */
public final class PageEntry {

    private final ItemTemplate item;
    private final Map<String, String> fields;
    private final ClickAction onClick;

    private PageEntry(ItemTemplate item, Map<String, String> fields, ClickAction onClick) {
        this.item = Objects.requireNonNull(item, "item");
        this.fields = fields;
        this.onClick = onClick;
    }

    /**
     * Entry showing a copy of {@code stack}.
     *
     * <pre>{@code PageEntry.of(new ItemStack(Material.DIAMOND)); }</pre>
     *
     * @param stack icon
     * @return entry
     */
    public static PageEntry of(ItemStack stack) {
        return new PageEntry(ItemTemplate.of(stack), Map.of(), null);
    }

    /**
     * Entry showing a template (placeholders resolved per viewer, {@code {item:*}} included).
     *
     * <pre>{@code PageEntry.of(ItemTemplate.of(Material.PAPER).name("<white>{item:name}")); }</pre>
     *
     * @param template icon
     * @return entry
     */
    public static PageEntry of(ItemTemplate template) {
        return new PageEntry(template, Map.of(), null);
    }

    /**
     * Entry showing a plain material.
     *
     * <pre>{@code PageEntry.of(Material.STONE).field("name", "Stone"); }</pre>
     *
     * @param material icon
     * @return entry
     */
    public static PageEntry of(Material material) {
        return of(ItemTemplate.of(material));
    }

    /**
     * Copy with a field, readable as {@code {item:<key>}}. Colours and decorations (MiniMessage or
     * legacy {@code &}) are kept; other tags such as {@code <click>} are shown as text.
     *
     * <pre>{@code entry.field("price", "100"); }</pre>
     *
     * @param key   field key
     * @param value value
     * @return copy
     */
    public PageEntry field(String key, String value) {
        Map<String, String> copy = new LinkedHashMap<>(fields);
        copy.put(Objects.requireNonNull(key, "key"), Objects.requireNonNull(value, "value"));
        return new PageEntry(item, Collections.unmodifiableMap(copy), onClick);
    }

    /**
     * Copy with a click handler (runs for any click, after the entry template's actions).
     *
     * <pre>{@code entry.onClick(ctx -> ctx.player().sendMessage("clicked")); }</pre>
     *
     * @param action handler
     * @return copy
     */
    public PageEntry onClick(ClickAction action) {
        return new PageEntry(item, fields, Objects.requireNonNull(action, "action"));
    }

    /** @return the icon template */
    public ItemTemplate item() {
        return item;
    }

    /**
     * Field value.
     *
     * <pre>{@code entry.field("name").orElse("?"); }</pre>
     *
     * @param key field key
     * @return value
     */
    public Optional<String> field(String key) {
        return Optional.ofNullable(fields.get(key));
    }

    /** @return all fields */
    public Map<String, String> fields() {
        return fields;
    }

    /** @return click handler */
    public Optional<ClickAction> onClick() {
        return Optional.ofNullable(onClick);
    }
}
