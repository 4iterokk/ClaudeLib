package dev.claudelib.api.menu;

import dev.claudelib.api.action.ClickAction;
import dev.claudelib.api.requirement.RequirementBlock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.plugin.Plugin;

/**
 * Java builder for {@link MenuDefinition}; produces exactly what the YAML parser produces.
 * Builder methods mirror YAML keys in camelCase ({@code display_name} is {@code .name(...)}).
 *
 * <pre>{@code
 * MenuDefinition confirm = Menu.builder(this, "confirm")
 *         .title("<red>Are you sure?")
 *         .rows(3)
 *         .item(MenuItem.builder()
 *                 .slot(11)
 *                 .item(ItemTemplate.of(Material.LIME_WOOL).name("<green>Yes"))
 *                 .onClick(ClickType.LEFT, ctx -> ctx.session().close()))
 *         .item(MenuItem.builder()
 *                 .slot(15)
 *                 .item(ItemTemplate.of(Material.RED_WOOL).name("<red>No"))
 *                 .actions("[back]"))
 *         .build();
 * ClaudeLib.api().menus().register(confirm);
 * }</pre>
 */
public final class Menu {

    private Menu() {
    }

    /**
     * New menu builder.
     *
     * <pre>{@code Menu.builder(this, "confirm"); }</pre>
     *
     * @param owner owning plugin
     * @param id    menu id, {@code [a-z0-9_-]+}
     * @return builder
     */
    public static Builder builder(Plugin owner, String id) {
        return new Builder(owner, id);
    }

    /**
     * Builder for {@link MenuDefinition}.
     *
     * <pre>{@code Menu.builder(this, "main").title("Main").rows(6).build(); }</pre>
     */
    public static final class Builder {
        private final Plugin owner;
        private final String id;
        private String title;
        private InventoryType type = InventoryType.CHEST;
        private int size = 27;
        private TextFormat textFormat;
        private final List<String> openCommands = new ArrayList<>();
        private Boolean registerCommand;
        private final List<String> args = new ArrayList<>();
        private String argsUsageMessage;
        private int updateInterval;
        private RequirementBlock openRequirement;
        private final List<ClickAction> openActions = new ArrayList<>();
        private final List<ClickAction> closeActions = new ArrayList<>();
        private String openSound;
        private PaginationSettings pagination;
        private MenuAnimation animation;
        private final List<Object> items = new ArrayList<>();

        private Builder(Plugin owner, String id) {
            this.owner = Objects.requireNonNull(owner, "owner");
            this.id = Objects.requireNonNull(id, "id");
        }

        /** @param title {@code menu_title} @return this */
        public Builder title(String title) {
            this.title = title;
            return this;
        }

        /** @param rows 1..6 ({@code rows}) @return this */
        public Builder rows(int rows) {
            this.size = rows * 9;
            return this;
        }

        /** @param size 9..54, multiple of 9 ({@code size}) @return this */
        public Builder size(int size) {
            this.size = size;
            return this;
        }

        /** @param type {@code inventory_type} @return this */
        public Builder type(InventoryType type) {
            this.type = Objects.requireNonNull(type, "type");
            return this;
        }

        /** @param format {@code text_format} @return this */
        public Builder textFormat(TextFormat format) {
            this.textFormat = format;
            return this;
        }

        /** @param commands {@code open_command} names @return this */
        public Builder openCommand(String... commands) {
            openCommands.addAll(Arrays.asList(commands));
            return this;
        }

        /** @param register {@code register_command} @return this */
        public Builder registerCommand(boolean register) {
            this.registerCommand = register;
            return this;
        }

        /** @param names {@code args} @return this */
        public Builder args(String... names) {
            args.addAll(Arrays.asList(names));
            return this;
        }

        /** @param message {@code args_usage_message} @return this */
        public Builder argsUsageMessage(String message) {
            this.argsUsageMessage = message;
            return this;
        }

        /** @param ticks {@code update_interval} @return this */
        public Builder updateInterval(int ticks) {
            this.updateInterval = ticks;
            return this;
        }

        /** @param block {@code open_requirement} @return this */
        public Builder openRequirement(RequirementBlock block) {
            this.openRequirement = block;
            return this;
        }

        /** @param lines {@code open_commands} @return this */
        public Builder openCommands(String... lines) {
            openActions.addAll(ClickAction.lines(lines));
            return this;
        }

        /** @param action open action @return this */
        public Builder onOpen(ClickAction action) {
            openActions.add(Objects.requireNonNull(action, "action"));
            return this;
        }

        /** @param lines {@code close_commands} @return this */
        public Builder closeCommands(String... lines) {
            closeActions.addAll(ClickAction.lines(lines));
            return this;
        }

        /** @param action close action @return this */
        public Builder onClose(ClickAction action) {
            closeActions.add(Objects.requireNonNull(action, "action"));
            return this;
        }

        /** @param sound {@code open_sound}, e.g. {@code "minecraft:block.chest.open 1 1"} @return this */
        public Builder openSound(String sound) {
            this.openSound = sound;
            return this;
        }

        /** @param pagination {@code pagination} @return this */
        public Builder pagination(PaginationSettings pagination) {
            this.pagination = pagination;
            return this;
        }

        /**
         * Opening animation ({@code animation}); optional.
         *
         * <pre>{@code builder.animation(MenuAnimation.builder().frame(0, 13).frame(2, 12, 14).build()); }</pre>
         *
         * @param animation animation, or {@code null} for none
         * @return this
         */
        public Builder animation(MenuAnimation animation) {
            this.animation = animation;
            return this;
        }

        /** @param item item builder (built on {@link #build()}) @return this */
        public Builder item(MenuItem.Builder item) {
            items.add(Objects.requireNonNull(item, "item"));
            return this;
        }

        /** @param item item definition @return this */
        public Builder item(MenuItemDefinition item) {
            items.add(Objects.requireNonNull(item, "item"));
            return this;
        }

        /**
         * Builds and validates the menu.
         *
         * <pre>{@code MenuDefinition def = builder.build(); }</pre>
         *
         * @return immutable definition
         * @throws MenuParseException if the title is missing, the size is invalid, or a slot is out of range
         */
        public MenuDefinition build() {
            MenuId menuId;
            try {
                menuId = MenuId.of(owner, id);
            } catch (IllegalArgumentException e) {
                throw new MenuParseException(e.getMessage(), List.of());
            }
            List<ConfigError> errors = new ArrayList<>();
            String file = menuId.toString();
            if (title == null) {
                errors.add(error(file, "menu_title", "Menu needs a title", "call .title(\"...\")"));
            }
            int realSize = size;
            if (type == InventoryType.CHEST) {
                if (size < 9 || size > 54 || size % 9 != 0) {
                    errors.add(error(file, "size", "Invalid size " + size, "use 9..54, a multiple of 9"));
                }
            } else {
                realSize = type.getDefaultSize();
            }
            List<MenuItemDefinition> built = new ArrayList<>();
            int n = 0;
            for (Object o : items) {
                n++;
                MenuItemDefinition def;
                try {
                    def = o instanceof MenuItem.Builder b ? b.build("item_" + n) : (MenuItemDefinition) o;
                } catch (MenuParseException e) {
                    errors.add(error(file, "items.item_" + n, e.getMessage(), "call .item(ItemTemplate.of(...))"));
                    continue;
                }
                if (def.slots().isEmpty() && !def.item().isSource()) {
                    errors.add(error(file, "items." + def.key(), "Item has no slot", "call .slot(n)"));
                }
                for (int slot : def.slots()) {
                    if (slot >= realSize) {
                        errors.add(error(file, "items." + def.key() + ".slot",
                                "Slot " + slot + " is outside the menu (size " + realSize + ")", null));
                    }
                }
                built.add(def);
            }
            if (pagination != null) {
                for (int slot : pagination.slots()) {
                    if (slot >= realSize) {
                        errors.add(error(file, "pagination.slots",
                                "Slot " + slot + " is outside the menu (size " + realSize + ")", null));
                    }
                }
            }
            if (animation != null) {
                for (int slot : animation.animatedSlots()) {
                    if (slot >= realSize) {
                        errors.add(error(file, "animation.frames",
                                "Slot " + slot + " is outside the menu (size " + realSize + ")", null));
                    }
                }
            }
            if (!errors.isEmpty()) {
                throw new MenuParseException("Invalid menu " + file, errors);
            }
            boolean register = registerCommand != null ? registerCommand : !openCommands.isEmpty();
            return new MenuDefinition(menuId, owner, title, type, realSize, Optional.ofNullable(textFormat),
                    openCommands, register, args, Optional.ofNullable(argsUsageMessage), updateInterval,
                    Optional.ofNullable(openRequirement), openActions, closeActions, Optional.ofNullable(openSound),
                    Optional.ofNullable(pagination), built, Optional.empty(), Optional.ofNullable(animation));
        }

        private static ConfigError error(String file, String path, String message, String hint) {
            return new ConfigError(file, 0, path, ConfigError.Severity.ERROR, message, Optional.ofNullable(hint));
        }
    }
}
