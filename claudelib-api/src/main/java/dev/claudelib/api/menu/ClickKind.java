package dev.claudelib.api.menu;

import java.util.Optional;
import org.bukkit.event.inventory.ClickType;

/**
 * Click categories used by menu items. {@link #ANY} is the fallback ({@code click_commands});
 * a specific kind ({@code left_click_commands}, ...) wins over it.
 *
 * <pre>{@code
 * MenuItem.builder().slot(4).onClick(ClickKind.RIGHT, ctx -> ctx.player().sendMessage("right!"));
 * }</pre>
 */
public enum ClickKind {
    ANY("click"),
    LEFT("left_click"),
    RIGHT("right_click"),
    SHIFT_LEFT("shift_left_click"),
    SHIFT_RIGHT("shift_right_click"),
    MIDDLE("middle_click"),
    DROP("drop_click"),
    NUMBER_KEY("number_key");

    private final String yamlPrefix;

    ClickKind(String yamlPrefix) {
        this.yamlPrefix = yamlPrefix;
    }

    /**
     * YAML key prefix, e.g. {@code left_click} for {@code left_click_commands}.
     *
     * <pre>{@code String key = ClickKind.LEFT.yamlPrefix() + "_commands"; }</pre>
     *
     * @return the prefix
     */
    public String yamlPrefix() {
        return yamlPrefix;
    }

    /**
     * Maps a Bukkit click type to a specific kind.
     *
     * <pre>{@code Optional<ClickKind> kind = ClickKind.of(event.getClick()); }</pre>
     *
     * @param type Bukkit click type
     * @return the specific kind, or empty if only {@link #ANY} handlers apply
     */
    public static Optional<ClickKind> of(ClickType type) {
        return Optional.ofNullable(switch (type) {
            case LEFT -> LEFT;
            case RIGHT -> RIGHT;
            case SHIFT_LEFT -> SHIFT_LEFT;
            case SHIFT_RIGHT -> SHIFT_RIGHT;
            case MIDDLE -> MIDDLE;
            case DROP, CONTROL_DROP -> DROP;
            case NUMBER_KEY -> NUMBER_KEY;
            default -> null;
        });
    }
}
