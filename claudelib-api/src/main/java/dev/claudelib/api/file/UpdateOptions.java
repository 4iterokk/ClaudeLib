package dev.claudelib.api.file;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable options for {@link FileUpdater}.
 *
 * <pre>{@code
 * UpdateOptions opts = UpdateOptions.builder()
 *         .ignore("items", "custom-messages")   // user-managed sections: never add/remove keys inside
 *         .versionKey("config-version")         // always set to the jar's value
 *         .removeObsolete(true)                 // drop keys that no longer exist in the jar copy
 *         .build();
 * }</pre>
 *
 * @param ignoredPaths   dot-separated paths whose contents belong to the user: if the path exists in the
 *                       file it is kept exactly as is (no keys added or removed inside it); if it is missing,
 *                       the default is copied once. Example: {@code "items"} for a menu file
 * @param removeObsolete remove keys that exist in the file but not in the default resource (default false).
 *                       Keys inside ignored paths are never removed
 * @param backup         when the file is rewritten, first copy the old version to {@code <file>.bak} (default true)
 * @param versionKey     optional dot-separated key that is always overwritten with the default value
 *                       (e.g. {@code "config-version"}); {@code null} = none
 */
public record UpdateOptions(Set<String> ignoredPaths, boolean removeObsolete, boolean backup, String versionKey) {

    private static final UpdateOptions DEFAULTS = builder().build();

    public UpdateOptions {
        ignoredPaths = Set.copyOf(Objects.requireNonNull(ignoredPaths, "ignoredPaths"));
        if (versionKey != null && versionKey.isBlank()) {
            versionKey = null;
        }
    }

    /**
     * Default options: add missing keys only, keep obsolete keys, write a backup when changing the file.
     *
     * <pre>{@code ClaudeLib.api().files().update(this, "config.yml", UpdateOptions.defaults()); }</pre>
     *
     * @return defaults
     */
    public static UpdateOptions defaults() {
        return DEFAULTS;
    }

    /**
     * New builder with defaults.
     *
     * <pre>{@code UpdateOptions o = UpdateOptions.builder().ignore("items").build(); }</pre>
     *
     * @return builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Whether {@code path} (dot-separated) is an ignored path or lies inside one.
     *
     * <pre>{@code boolean userManaged = opts.isIgnored("items.close"); }</pre>
     *
     * @param path dot-separated path
     * @return true if ignored
     */
    public boolean isIgnored(String path) {
        for (String ignored : ignoredPaths) {
            if (path.equals(ignored) || path.startsWith(ignored + ".")) {
                return true;
            }
        }
        return false;
    }

    /**
     * Builder for {@link UpdateOptions}.
     *
     * <pre>{@code UpdateOptions o = UpdateOptions.builder().removeObsolete(true).backup(true).build(); }</pre>
     */
    public static final class Builder {
        private final Set<String> ignored = new LinkedHashSet<>();
        private boolean removeObsolete;
        private boolean backup = true;
        private String versionKey;

        private Builder() {
        }

        /**
         * Marks user-managed paths (see {@link UpdateOptions#ignoredPaths()}).
         *
         * <pre>{@code builder.ignore("items", "kits"); }</pre>
         *
         * @param paths dot-separated paths
         * @return this
         */
        public Builder ignore(String... paths) {
            for (String p : paths) {
                ignored.add(Objects.requireNonNull(p, "path"));
            }
            return this;
        }

        /**
         * Marks user-managed paths (see {@link UpdateOptions#ignoredPaths()}).
         *
         * <pre>{@code builder.ignore(List.of("items")); }</pre>
         *
         * @param paths dot-separated paths
         * @return this
         */
        public Builder ignore(Collection<String> paths) {
            paths.forEach(p -> ignored.add(Objects.requireNonNull(p, "path")));
            return this;
        }

        /**
         * Remove keys that are not in the default resource.
         *
         * <pre>{@code builder.removeObsolete(true); }</pre>
         *
         * @param remove true to remove
         * @return this
         */
        public Builder removeObsolete(boolean remove) {
            this.removeObsolete = remove;
            return this;
        }

        /**
         * Write {@code <file>.bak} before rewriting.
         *
         * <pre>{@code builder.backup(false); }</pre>
         *
         * @param backup true to back up
         * @return this
         */
        public Builder backup(boolean backup) {
            this.backup = backup;
            return this;
        }

        /**
         * Key that is always set to the default value, e.g. {@code "config-version"}.
         *
         * <pre>{@code builder.versionKey("config-version"); }</pre>
         *
         * @param key dot-separated key, {@code null} = none
         * @return this
         */
        public Builder versionKey(String key) {
            this.versionKey = key;
            return this;
        }

        /**
         * Builds the options.
         *
         * <pre>{@code UpdateOptions o = builder.build(); }</pre>
         *
         * @return options
         */
        public UpdateOptions build() {
            return new UpdateOptions(ignored, removeObsolete, backup, versionKey);
        }
    }
}
