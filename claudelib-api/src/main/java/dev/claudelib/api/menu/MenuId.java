package dev.claudelib.api.menu;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import org.bukkit.plugin.Plugin;

/**
 * Namespaced menu identifier: {@code <plugin namespace>:<menu id>}, e.g. {@code claudeduels:kits}.
 *
 * <pre>{@code
 * MenuId kits = MenuId.of(this, "kits");          // claudeduels:kits
 * MenuId other = MenuId.parse("claudeshop:main");
 * }</pre>
 *
 * @param namespace lower-case plugin namespace
 * @param key       menu id, {@code [a-z0-9_-]+}
 */
public record MenuId(String namespace, String key) {

    /** Allowed menu id characters. */
    public static final Pattern KEY_PATTERN = Pattern.compile("[a-z0-9_-]+");
    /** Allowed namespace characters. */
    public static final Pattern NAMESPACE_PATTERN = Pattern.compile("[a-z0-9_.-]+");

    public MenuId {
        Objects.requireNonNull(namespace, "namespace");
        Objects.requireNonNull(key, "key");
        if (!NAMESPACE_PATTERN.matcher(namespace).matches()) {
            throw new IllegalArgumentException("Invalid menu namespace '" + namespace + "', expected [a-z0-9_.-]+");
        }
        if (!KEY_PATTERN.matcher(key).matches()) {
            throw new IllegalArgumentException("Invalid menu id '" + key + "', expected [a-z0-9_-]+");
        }
    }

    /**
     * Creates an id in the namespace of {@code plugin}.
     *
     * <pre>{@code MenuId id = MenuId.of(this, "kits"); }</pre>
     *
     * @param plugin owning plugin
     * @param key    menu id
     * @return the id
     */
    public static MenuId of(Plugin plugin, String key) {
        return new MenuId(namespace(plugin), key);
    }

    /**
     * Parses {@code namespace:key}.
     *
     * <pre>{@code MenuId id = MenuId.parse("claudeduels:kits"); }</pre>
     *
     * @param value text to parse
     * @return the id
     * @throws IllegalArgumentException if there is no namespace or the text is invalid
     */
    public static MenuId parse(String value) {
        int colon = value.indexOf(':');
        if (colon < 0) {
            throw new IllegalArgumentException("Menu id '" + value + "' has no namespace, expected plugin:id");
        }
        return new MenuId(value.substring(0, colon), value.substring(colon + 1));
    }

    /**
     * Parses {@code namespace:key}, or a bare {@code key} resolved against {@code defaultNamespace}.
     *
     * <pre>{@code MenuId id = MenuId.parse("stats", "claudeduels"); }</pre>
     *
     * @param value            text to parse
     * @param defaultNamespace namespace used when {@code value} has none
     * @return the id
     */
    public static MenuId parse(String value, String defaultNamespace) {
        return value.indexOf(':') < 0 ? new MenuId(defaultNamespace, value) : parse(value);
    }

    /**
     * Namespace ClaudeLib uses for a plugin: its name, lower-cased, spaces replaced by {@code _}.
     *
     * <pre>{@code String ns = MenuId.namespace(this); // "claudeduels" }</pre>
     *
     * @param plugin the plugin
     * @return the namespace
     */
    public static String namespace(Plugin plugin) {
        return plugin.getName().toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    @Override
    public String toString() {
        return namespace + ":" + key;
    }
}
