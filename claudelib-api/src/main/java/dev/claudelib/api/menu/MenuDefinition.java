package dev.claudelib.api.menu;

import dev.claudelib.api.action.ClickAction;
import dev.claudelib.api.requirement.RequirementBlock;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.plugin.Plugin;

/**
 * Immutable menu. Produced by the YAML parser or by {@link Menu#builder(Plugin, String)}; both
 * produce the same type. Per-player state lives in {@link MenuSession}.
 *
 * <pre>{@code
 * MenuDefinition def = Menu.builder(this, "confirm").title("<red>Sure?").rows(3).build();
 * ClaudeLib.api().menus().register(def);
 * }</pre>
 *
 * @param id               menu id
 * @param owner            owning plugin
 * @param title            {@code menu_title} (unparsed)
 * @param inventoryType    {@code inventory_type}
 * @param size             slot count
 * @param textFormat       {@code text_format}; empty = config default
 * @param openCommands     {@code open_command} names
 * @param registerCommand  {@code register_command}
 * @param args             {@code args} names
 * @param argsUsageMessage {@code args_usage_message}
 * @param updateInterval   {@code update_interval} in ticks, 0 = off
 * @param openRequirement  {@code open_requirement}
 * @param openActions      {@code open_commands}
 * @param closeActions     {@code close_commands}
 * @param openSound        {@code open_sound}
 * @param pagination       {@code pagination}
 * @param items            items in declaration order
 * @param source           YAML file, if loaded from one
 * @param animation        {@code animation}: optional opening animation (empty = everything shown at once)
 */
public record MenuDefinition(
        MenuId id,
        Plugin owner,
        String title,
        InventoryType inventoryType,
        int size,
        Optional<TextFormat> textFormat,
        List<String> openCommands,
        boolean registerCommand,
        List<String> args,
        Optional<String> argsUsageMessage,
        int updateInterval,
        Optional<RequirementBlock> openRequirement,
        List<ClickAction> openActions,
        List<ClickAction> closeActions,
        Optional<String> openSound,
        Optional<PaginationSettings> pagination,
        List<MenuItemDefinition> items,
        Optional<Path> source,
        Optional<MenuAnimation> animation) {

    public MenuDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(inventoryType, "inventoryType");
        Objects.requireNonNull(textFormat, "textFormat");
        Objects.requireNonNull(argsUsageMessage, "argsUsageMessage");
        Objects.requireNonNull(openRequirement, "openRequirement");
        Objects.requireNonNull(openSound, "openSound");
        Objects.requireNonNull(pagination, "pagination");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(animation, "animation");
        openCommands = List.copyOf(openCommands);
        args = List.copyOf(args);
        openActions = List.copyOf(openActions);
        closeActions = List.copyOf(closeActions);
        items = List.copyOf(items);
    }

    /**
     * Constructor without animation (pre-1.4 signature, kept for compatibility).
     *
     * <pre>{@code new MenuDefinition(id, owner, title, type, size, ..., items, Optional.empty()); }</pre>
     */
    public MenuDefinition(MenuId id, Plugin owner, String title, InventoryType inventoryType, int size,
                          Optional<TextFormat> textFormat, List<String> openCommands, boolean registerCommand,
                          List<String> args, Optional<String> argsUsageMessage, int updateInterval,
                          Optional<RequirementBlock> openRequirement, List<ClickAction> openActions,
                          List<ClickAction> closeActions, Optional<String> openSound,
                          Optional<PaginationSettings> pagination, List<MenuItemDefinition> items,
                          Optional<Path> source) {
        this(id, owner, title, inventoryType, size, textFormat, openCommands, registerCommand, args,
                argsUsageMessage, updateInterval, openRequirement, openActions, closeActions, openSound, pagination,
                items, source, Optional.empty());
    }

    /**
     * Copy with another animation.
     *
     * <pre>{@code def = def.withAnimation(MenuAnimation.builder().frame(0, 4).build()); }</pre>
     *
     * @param animation animation, or {@code null} for none
     * @return copy
     */
    public MenuDefinition withAnimation(MenuAnimation animation) {
        return new MenuDefinition(id, owner, title, inventoryType, size, textFormat, openCommands, registerCommand,
                args, argsUsageMessage, updateInterval, openRequirement, openActions, closeActions, openSound,
                pagination, items, source, Optional.ofNullable(animation));
    }

    /**
     * Number of rows for chest menus.
     *
     * <pre>{@code int rows = def.rows(); }</pre>
     *
     * @return {@code size / 9}
     */
    public int rows() {
        return size / 9;
    }

    /**
     * Item by key.
     *
     * <pre>{@code def.item("close").ifPresent(...); }</pre>
     *
     * @param key item key
     * @return item
     */
    public Optional<MenuItemDefinition> item(String key) {
        return items.stream().filter(i -> i.key().equals(key)).findFirst();
    }
}
