package dev.claudelib.api.menu;

import java.util.List;

/**
 * Thrown by {@link Menu.Builder#build()} and {@link MenuItem.Builder#build()} when a definition is
 * invalid. Loading YAML never throws; it reports {@link ConfigError}s instead.
 *
 * <pre>{@code
 * try { Menu.builder(this, "x").build(); } catch (MenuParseException e) { e.errors(); }
 * }</pre>
 */
public class MenuParseException extends RuntimeException {

    private static final long serialVersionUID = 1L;
    private final transient List<ConfigError> errors;

    /**
     * @param message summary
     * @param errors  details
     */
    public MenuParseException(String message, List<ConfigError> errors) {
        super(message + (errors.isEmpty() ? "" : ": " + errors));
        this.errors = List.copyOf(errors);
    }

    /** @return the errors */
    public List<ConfigError> errors() {
        return errors;
    }
}
