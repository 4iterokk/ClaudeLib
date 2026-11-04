package dev.claudelib.api.menu;

import dev.claudelib.api.action.ClickAction;
import dev.claudelib.api.item.ItemTemplate;
import dev.claudelib.api.requirement.RequirementBlock;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.bukkit.event.inventory.ClickType;

/**
 * Java builder for {@link MenuItemDefinition}; mirrors the YAML item keys.
 *
 * <pre>{@code
 * MenuItem.builder()
 *         .slot(11)
 *         .item(ItemTemplate.of(Material.LIME_WOOL).name("<green>Yes"))
 *         .onClick(ClickType.LEFT, ctx -> ctx.session().close())
 *         .actions("[message] <gray>Any other click");
 * }</pre>
 */
public final class MenuItem {

    private MenuItem() {
    }

    /**
     * New item builder.
     *
     * <pre>{@code MenuItem.Builder b = MenuItem.builder(); }</pre>
     *
     * @return builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Builder for {@link MenuItemDefinition}.
     *
     * <pre>{@code MenuItem.builder().key("close").slot(49).item(template).actions("[close]").build(); }</pre>
     */
    public static final class Builder {
        private String key;
        private final Set<Integer> slots = new LinkedHashSet<>();
        private int priority;
        private boolean update;
        private ItemTemplate item;
        private RequirementBlock viewRequirement;
        private RequirementBlock clickRequirement;
        private final Map<ClickKind, List<ClickAction>> actions = new EnumMap<>(ClickKind.class);
        private final Map<ClickKind, RequirementBlock> requirements = new EnumMap<>(ClickKind.class);

        private Builder() {
        }

        /** @param key item key (defaults to {@code item_<n>}) @return this */
        public Builder key(String key) {
            this.key = key;
            return this;
        }

        /** @param slot slot ({@code slot}) @return this */
        public Builder slot(int slot) {
            slots.add(slot);
            return this;
        }

        /** @param slots slots ({@code slots}) @return this */
        public Builder slots(int... slots) {
            for (int s : slots) {
                this.slots.add(s);
            }
            return this;
        }

        /** @param spec slot spec such as {@code "0-8,17"} @return this */
        public Builder slots(String spec) {
            slots.addAll(Slots.parse(spec));
            return this;
        }

        /** @param priority lower wins @return this */
        public Builder priority(int priority) {
            this.priority = priority;
            return this;
        }

        /** @param update re-render on {@code update_interval} @return this */
        public Builder update(boolean update) {
            this.update = update;
            return this;
        }

        /** @param item template @return this */
        public Builder item(ItemTemplate item) {
            this.item = item;
            return this;
        }

        /** @param block {@code view_requirement} @return this */
        public Builder viewRequirement(RequirementBlock block) {
            this.viewRequirement = block;
            return this;
        }

        /** @param block {@code click_requirement} (all clicks) @return this */
        public Builder clickRequirement(RequirementBlock block) {
            this.clickRequirement = block;
            return this;
        }

        /** @param kind click kind @param block {@code <kind>_requirement} @return this */
        public Builder clickRequirement(ClickKind kind, RequirementBlock block) {
            requirements.put(kind, block);
            return this;
        }

        /** @param action handler for any click ({@code click_commands}) @return this */
        public Builder onClick(ClickAction action) {
            return onClick(ClickKind.ANY, action);
        }

        /** @param kind click kind @param action handler @return this */
        public Builder onClick(ClickKind kind, ClickAction action) {
            actions.computeIfAbsent(kind, k -> new ArrayList<>()).add(Objects.requireNonNull(action, "action"));
            return this;
        }

        /**
         * Handler for a Bukkit click type.
         *
         * <pre>{@code builder.onClick(ClickType.LEFT, ctx -> ...); }</pre>
         *
         * @param type   Bukkit click type (must map to a {@link ClickKind})
         * @param action handler
         * @return this
         * @throws IllegalArgumentException for click types without a ClaudeLib kind (e.g. DOUBLE_CLICK)
         */
        public Builder onClick(ClickType type, ClickAction action) {
            ClickKind kind = ClickKind.of(type)
                    .orElseThrow(() -> new IllegalArgumentException("Unsupported click type " + type));
            return onClick(kind, action);
        }

        /** @param lines action lines for any click @return this */
        public Builder actions(String... lines) {
            return actions(ClickKind.ANY, lines);
        }

        /** @param kind click kind @param lines action lines @return this */
        public Builder actions(ClickKind kind, String... lines) {
            for (String line : lines) {
                onClick(kind, ClickAction.of(line));
            }
            return this;
        }

        /**
         * Builds the item.
         *
         * <pre>{@code MenuItemDefinition def = builder.build(); }</pre>
         *
         * @return definition
         * @throws MenuParseException if no item template is set
         */
        public MenuItemDefinition build() {
            return build(key == null ? "item" : key);
        }

        MenuItemDefinition build(String defaultKey) {
            if (item == null) {
                throw new MenuParseException("Item '" + (key == null ? defaultKey : key) + "' has no item template",
                        List.of());
            }
            Map<ClickKind, ClickHandler> handlers = new EnumMap<>(ClickKind.class);
            Set<ClickKind> kinds = new LinkedHashSet<>(actions.keySet());
            kinds.addAll(requirements.keySet());
            for (ClickKind kind : kinds) {
                handlers.put(kind, new ClickHandler(Optional.ofNullable(requirements.get(kind)),
                        actions.getOrDefault(kind, List.of())));
            }
            return new MenuItemDefinition(key == null ? defaultKey : key, new ArrayList<>(slots), priority, update, item,
                    Optional.ofNullable(viewRequirement), Optional.ofNullable(clickRequirement), handlers);
        }
    }
}
