package dev.claudelib.api.menu;

/**
 * Thrown when a menu id is not registered.
 *
 * <pre>{@code
 * try { menus.get(id); } catch (MenuNotFoundException e) { getLogger().warning(e.getMessage()); }
 * }</pre>
 */
public class MenuNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;
    private final transient MenuId id;

    /**
     * @param id missing id
     */
    public MenuNotFoundException(MenuId id) {
        super("Menu not found: " + id);
        this.id = id;
    }

    /** @return the missing id */
    public MenuId id() {
        return id;
    }
}
