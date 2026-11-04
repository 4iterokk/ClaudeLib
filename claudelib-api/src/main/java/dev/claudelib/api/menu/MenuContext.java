package dev.claudelib.api.menu;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable data passed when a menu is opened: typed values ({@link ContextKey}) and named
 * string args ({@code {arg:<name>}}).
 *
 * <pre>{@code
 * MenuContext ctx = MenuContext.builder()
 *         .put(Keys.ARENA, arena)
 *         .arg("target", target.getName())
 *         .build();
 * }</pre>
 */
public final class MenuContext {

    private static final MenuContext EMPTY = new MenuContext(Map.of(), Map.of());

    private final Map<String, Object> values;
    private final Map<String, String> args;

    private MenuContext(Map<String, Object> values, Map<String, String> args) {
        this.values = values;
        this.args = args;
    }

    /**
     * Empty context.
     *
     * <pre>{@code menus.open(player, id, MenuContext.empty()); }</pre>
     *
     * @return the shared empty context
     */
    public static MenuContext empty() {
        return EMPTY;
    }

    /**
     * New builder.
     *
     * <pre>{@code MenuContext.builder().arg("target", "Steve").build(); }</pre>
     *
     * @return builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Builder pre-filled with this context's data.
     *
     * <pre>{@code MenuContext next = ctx.toBuilder().arg("tab", "2").build(); }</pre>
     *
     * @return builder
     */
    public Builder toBuilder() {
        Builder b = new Builder();
        b.values.putAll(values);
        b.args.putAll(args);
        return b;
    }

    /**
     * Returns the value for {@code key}.
     *
     * <pre>{@code Arena arena = ctx.get(Keys.ARENA); }</pre>
     *
     * @param key key
     * @param <T> value type
     * @return the value
     * @throws NoSuchElementException if absent
     */
    public <T> T get(ContextKey<T> key) {
        return find(key).orElseThrow(() -> new NoSuchElementException("No context value '" + key.name() + "'"));
    }

    /**
     * Returns the value for {@code key} if present and of the right type.
     *
     * <pre>{@code ctx.find(Keys.ARENA).ifPresent(a -> ...); }</pre>
     *
     * @param key key
     * @param <T> value type
     * @return the value
     */
    public <T> Optional<T> find(ContextKey<T> key) {
        Object v = values.get(key.name());
        return key.type().isInstance(v) ? Optional.of(key.type().cast(v)) : Optional.empty();
    }

    /**
     * Raw value by name (used by {@code {ctx:name}}).
     *
     * <pre>{@code Optional<Object> v = ctx.raw("arena"); }</pre>
     *
     * @param name key name
     * @return value
     */
    public Optional<Object> raw(String name) {
        return Optional.ofNullable(values.get(name));
    }

    /**
     * Named argument ({@code {arg:name}}).
     *
     * <pre>{@code String target = ctx.arg("target").orElse("nobody"); }</pre>
     *
     * @param name arg name
     * @return value
     */
    public Optional<String> arg(String name) {
        return Optional.ofNullable(args.get(name));
    }

    /**
     * All named args.
     *
     * <pre>{@code ctx.args().forEach((k, v) -> ...); }</pre>
     *
     * @return unmodifiable map
     */
    public Map<String, String> args() {
        return args;
    }

    /**
     * All typed values by key name.
     *
     * <pre>{@code ctx.values().keySet(); }</pre>
     *
     * @return unmodifiable map
     */
    public Map<String, Object> values() {
        return values;
    }

    @Override
    public String toString() {
        return "MenuContext{values=" + values.keySet() + ", args=" + args + "}";
    }

    /**
     * Builder for {@link MenuContext}.
     *
     * <pre>{@code MenuContext.builder().put(KEY, value).arg("x", "1").build(); }</pre>
     */
    public static final class Builder {
        private final Map<String, Object> values = new LinkedHashMap<>();
        private final Map<String, String> args = new LinkedHashMap<>();

        private Builder() {
        }

        /**
         * Puts a typed value.
         *
         * <pre>{@code builder.put(Keys.ARENA, arena); }</pre>
         *
         * @param key   key
         * @param value value
         * @param <T>   type
         * @return this
         */
        public <T> Builder put(ContextKey<T> key, T value) {
            values.put(key.name(), Objects.requireNonNull(value, "value"));
            return this;
        }

        /**
         * Puts a named string arg.
         *
         * <pre>{@code builder.arg("target", "Steve"); }</pre>
         *
         * @param name  name
         * @param value value
         * @return this
         */
        public Builder arg(String name, String value) {
            args.put(name, Objects.requireNonNull(value, "value"));
            return this;
        }

        /**
         * Builds the context.
         *
         * <pre>{@code MenuContext ctx = builder.build(); }</pre>
         *
         * @return immutable context
         */
        public MenuContext build() {
            if (values.isEmpty() && args.isEmpty()) {
                return EMPTY;
            }
            return new MenuContext(Collections.unmodifiableMap(new LinkedHashMap<>(values)),
                    Collections.unmodifiableMap(new LinkedHashMap<>(args)));
        }
    }
}
