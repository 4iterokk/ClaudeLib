package dev.claudelib.api.requirement;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The YAML keys of one requirement (everything except {@code type}, {@code optional},
 * {@code success_commands} and {@code deny_commands}). Values are kept as raw text so they may
 * contain placeholders; numeric getters only work for literal numbers.
 *
 * <pre>{@code
 * RequirementFactory f = cfg -> {
 *     String perm = cfg.requireString("permission");
 *     return ctx -> ctx.player().hasPermission(perm);
 * };
 * }</pre>
 */
public final class RequirementConfig {

    private final String type;
    private final Map<String, Object> values;

    /**
     * @param type   requirement type as written (without {@code !})
     * @param values raw values (strings, numbers, booleans, lists)
     */
    public RequirementConfig(String type, Map<String, Object> values) {
        this.type = type;
        this.values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    /** @return requirement type */
    public String type() {
        return type;
    }

    /** @return all raw values */
    public Map<String, Object> values() {
        return values;
    }

    /**
     * Whether a key is present.
     *
     * <pre>{@code if (cfg.has("amount")) ... }</pre>
     *
     * @param key key
     * @return presence
     */
    public boolean has(String key) {
        return values.containsKey(key);
    }

    /**
     * String value.
     *
     * <pre>{@code String input = cfg.string("input").orElse(""); }</pre>
     *
     * @param key key
     * @return value as text
     */
    public Optional<String> string(String key) {
        Object v = values.get(key);
        return v == null || v instanceof List<?> ? Optional.empty() : Optional.of(String.valueOf(v));
    }

    /**
     * Required string value.
     *
     * <pre>{@code String perm = cfg.requireString("permission"); }</pre>
     *
     * @param key key
     * @return value
     * @throws RequirementConfigException if missing
     */
    public String requireString(String key) {
        return string(key).orElseThrow(() -> new RequirementConfigException(
                "Requirement '" + type + "' needs key '" + key + "'"));
    }

    /**
     * Integer value.
     *
     * <pre>{@code int ticks = cfg.getInt("ticks", 20); }</pre>
     *
     * @param key key
     * @param def default when missing
     * @return value
     * @throws RequirementConfigException if present but not an integer
     */
    public int getInt(String key, int def) {
        return string(key).map(s -> parseInt(key, s)).orElse(def);
    }

    /**
     * Required integer value.
     *
     * <pre>{@code int elo = cfg.requireInt("elo"); }</pre>
     *
     * @param key key
     * @return value
     * @throws RequirementConfigException if missing or not an integer
     */
    public int requireInt(String key) {
        return parseInt(key, requireString(key));
    }

    /**
     * Double value.
     *
     * <pre>{@code double d = cfg.getDouble("distance", 5); }</pre>
     *
     * @param key key
     * @param def default when missing
     * @return value
     * @throws RequirementConfigException if present but not a number
     */
    public double getDouble(String key, double def) {
        return string(key).map(s -> parseDouble(key, s)).orElse(def);
    }

    /**
     * Boolean value ({@code true}/{@code false}).
     *
     * <pre>{@code boolean levels = cfg.getBoolean("level", false); }</pre>
     *
     * @param key key
     * @param def default when missing
     * @return value
     */
    public boolean getBoolean(String key, boolean def) {
        return string(key).map(Boolean::parseBoolean).orElse(def);
    }

    /**
     * List of strings (a single scalar becomes a one-element list).
     *
     * <pre>{@code List<String> lore = cfg.stringList("lore"); }</pre>
     *
     * @param key key
     * @return values, empty if missing
     */
    public List<String> stringList(String key) {
        Object v = values.get(key);
        if (v == null) {
            return List.of();
        }
        if (v instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of(String.valueOf(v));
    }

    private int parseInt(String key, String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            throw new RequirementConfigException("Key '" + key + "' of requirement '" + type
                    + "' must be an integer, got '" + s + "'");
        }
    }

    private double parseDouble(String key, String s) {
        try {
            return Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            throw new RequirementConfigException("Key '" + key + "' of requirement '" + type
                    + "' must be a number, got '" + s + "'");
        }
    }
}
