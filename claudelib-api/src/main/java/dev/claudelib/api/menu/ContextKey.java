package dev.claudelib.api.menu;

import java.util.Objects;

/**
 * Typed key for {@link MenuContext} values. Values are also readable in YAML as {@code {ctx:<name>}}.
 *
 * <pre>{@code
 * public static final ContextKey<Arena> ARENA = ContextKey.of("arena", Arena.class);
 * }</pre>
 *
 * @param name key name ({@code {ctx:name}})
 * @param type value type
 * @param <T>  value type
 */
public record ContextKey<T>(String name, Class<T> type) {

    public ContextKey {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
    }

    /**
     * Creates a key.
     *
     * <pre>{@code ContextKey<Runnable> CALLBACK = ContextKey.of("callback", Runnable.class); }</pre>
     *
     * @param name key name
     * @param type value type
     * @param <T>  value type
     * @return the key
     */
    public static <T> ContextKey<T> of(String name, Class<T> type) {
        return new ContextKey<>(name, type);
    }
}
