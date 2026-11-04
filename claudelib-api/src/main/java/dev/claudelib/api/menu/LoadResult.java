package dev.claudelib.api.menu;

import java.util.ArrayList;
import java.util.List;

/**
 * Result of loading or validating menus.
 *
 * <pre>{@code
 * LoadResult result = menus.loadDirectory(this, getDataFolder().toPath().resolve("menus"));
 * result.errors().forEach(e -> getLogger().warning(e.toString()));
 * }</pre>
 *
 * @param loaded menus that were registered (or would be, for validation)
 * @param errors all errors and warnings
 */
public record LoadResult(List<MenuId> loaded, List<ConfigError> errors) {

    public LoadResult {
        loaded = List.copyOf(loaded);
        errors = List.copyOf(errors);
    }

    /**
     * Empty result.
     *
     * <pre>{@code LoadResult r = LoadResult.empty(); }</pre>
     *
     * @return empty result
     */
    public static LoadResult empty() {
        return new LoadResult(List.of(), List.of());
    }

    /**
     * Whether any {@link ConfigError.Severity#ERROR} was reported.
     *
     * <pre>{@code if (result.hasErrors()) ... }</pre>
     *
     * @return true if errors exist
     */
    public boolean hasErrors() {
        return errors.stream().anyMatch(e -> e.severity() == ConfigError.Severity.ERROR);
    }

    /**
     * Merges two results.
     *
     * <pre>{@code LoadResult all = a.merge(b); }</pre>
     *
     * @param other other result
     * @return merged
     */
    public LoadResult merge(LoadResult other) {
        List<MenuId> l = new ArrayList<>(loaded);
        l.addAll(other.loaded);
        List<ConfigError> e = new ArrayList<>(errors);
        e.addAll(other.errors);
        return new LoadResult(l, e);
    }
}
