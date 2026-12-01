package dev.claudelib.core.file;

import dev.claudelib.api.file.FileUpdater;
import dev.claudelib.api.file.UpdateOptions;
import dev.claudelib.api.file.UpdateResult;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

/**
 * Adds keys missing from a YAML file on disk using the jar copy as reference. User values, user comments
 * and user key order are kept; new keys are inserted after their preceding sibling from the jar copy.
 */
public final class FileUpdaterImpl implements FileUpdater {

    /** Stateless shared instance (also used by ClaudeLib for its own files before {@code Core} exists). */
    public static final FileUpdaterImpl INSTANCE = new FileUpdaterImpl();

    /** Internal path separator, so keys containing dots (permission nodes...) stay single keys. */
    private static final char SEP = '\u001F';
    private static final int WIDTH = 10_000;
    private static final int LOG_LIMIT = 10;

    @Override
    public UpdateResult update(Plugin plugin, String resource) {
        return update(plugin, resource, UpdateOptions.defaults());
    }

    @Override
    public UpdateResult update(Plugin plugin, String resource, UpdateOptions options) {
        String res = normalise(resource);
        return update(plugin, res, plugin.getDataFolder().toPath().resolve(res), options);
    }

    @Override
    public UpdateResult update(Plugin plugin, String resource, Path target, UpdateOptions options) {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(options, "options");
        String res = normalise(resource);
        byte[] defaults = readResource(plugin, res);
        String name = display(plugin, target);

        try {
            if (Files.notExists(target)) {
                Path parent = target.toAbsolutePath().getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                Files.write(target, defaults);
                return new UpdateResult(target, UpdateResult.Status.CREATED, List.of(), List.of(),
                        Optional.empty(), Optional.empty());
            }
            String userText = Files.readString(target, StandardCharsets.UTF_8);
            YamlConfiguration user = yaml();
            YamlConfiguration def = yaml();
            try {
                user.loadFromString(userText);
            } catch (InvalidConfigurationException e) {
                return fail(plugin, target, name + " is not valid YAML, not updating it: " + firstLine(e));
            }
            try {
                def.loadFromString(new String(defaults, StandardCharsets.UTF_8));
            } catch (InvalidConfigurationException e) {
                throw new IllegalArgumentException("Bundled resource " + res + " of " + plugin.getName()
                        + " is not valid YAML: " + firstLine(e), e);
            }

            Merge merge = new Merge(options);
            YamlConfiguration out = yaml();
            out.options().setHeader(user.options().getHeader());
            out.options().setFooter(user.options().getFooter());
            merge.section(def, user, out, "");

            if (merge.added.isEmpty() && merge.removed.isEmpty() && merge.version == null) {
                return new UpdateResult(target, UpdateResult.Status.UP_TO_DATE, List.of(), List.of(),
                        Optional.empty(), Optional.empty());
            }

            Optional<Path> backup = Optional.empty();
            if (options.backup()) {
                Path bak = target.resolveSibling(target.getFileName() + ".bak");
                Files.copy(target, bak, StandardCopyOption.REPLACE_EXISTING);
                backup = Optional.of(bak);
            }
            writeAtomically(target, out.saveToString());
            log(plugin, name, merge);
            return new UpdateResult(target, UpdateResult.Status.UPDATED, merge.added, merge.removed,
                    backup, Optional.empty());
        } catch (IOException e) {
            return fail(plugin, target, "Could not update " + name + ": " + e);
        }
    }

    // ---- merging ---------------------------------------------------------------------------

    private static final class Merge {
        private final UpdateOptions options;
        private final List<String> added = new ArrayList<>();
        private final List<String> removed = new ArrayList<>();
        private String version;

        private Merge(UpdateOptions options) {
            this.options = options;
        }

        void section(ConfigurationSection def, ConfigurationSection user, ConfigurationSection out, String prefix) {
            List<String> defKeys = new ArrayList<>(def.getKeys(false));
            Set<String> userKeys = user.getKeys(false);

            // User order first; each missing default key goes right after its preceding default sibling.
            List<String> order = new ArrayList<>(userKeys);
            for (int i = 0; i < defKeys.size(); i++) {
                String key = defKeys.get(i);
                if (!userKeys.contains(key)) {
                    int at = i == 0 ? 0 : order.indexOf(defKeys.get(i - 1)) + 1;
                    order.add(at, key);
                }
            }

            Set<String> defSet = new LinkedHashSet<>(defKeys);
            for (String key : order) {
                String path = prefix.isEmpty() ? key : prefix + "." + key;
                boolean inDef = defSet.contains(key);
                boolean inUser = userKeys.contains(key);

                if (inDef && path.equals(options.versionKey()) && !def.isConfigurationSection(key)) {
                    Object dv = def.get(key);
                    Object uv = user.get(key);
                    out.set(key, dv);
                    copyComments(inUser ? user : def, key, out);
                    if (!Objects.equals(String.valueOf(uv), String.valueOf(dv))) {
                        version = uv + " -> " + dv;
                    }
                } else if (inDef && inUser) {
                    if (def.isConfigurationSection(key) && user.isConfigurationSection(key)
                            && !options.isIgnored(path)) {
                        ConfigurationSection child = out.createSection(key);
                        copyComments(user, key, out);
                        section(def.getConfigurationSection(key), user.getConfigurationSection(key), child, path);
                    } else {
                        copy(user, key, out);
                    }
                } else if (inDef) {
                    copy(def, key, out);
                    added.add(path);
                } else if (options.removeObsolete() && !options.isIgnored(path) && !containsIgnored(path)) {
                    removed.add(path);
                } else {
                    copy(user, key, out);
                }
            }
        }

        private boolean containsIgnored(String path) {
            String p = path + ".";
            return options.ignoredPaths().stream().anyMatch(i -> i.startsWith(p));
        }
    }

    private static void copy(ConfigurationSection src, String key, ConfigurationSection dst) {
        Object value = src.get(key);
        if (value instanceof ConfigurationSection section) {
            ConfigurationSection child = dst.createSection(key);
            for (String k : section.getKeys(false)) {
                copy(section, k, child);
            }
        } else {
            dst.set(key, value);
        }
        copyComments(src, key, dst);
    }

    private static void copyComments(ConfigurationSection src, String key, ConfigurationSection dst) {
        dst.setComments(key, src.getComments(key));
        dst.setInlineComments(key, src.getInlineComments(key));
    }

    // ---- helpers ---------------------------------------------------------------------------

    private static YamlConfiguration yaml() {
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.options().pathSeparator(SEP);
        cfg.options().parseComments(true);
        cfg.options().width(WIDTH);
        return cfg;
    }

    private static String normalise(String resource) {
        Objects.requireNonNull(resource, "resource");
        String res = resource.replace('\\', '/');
        while (res.startsWith("/")) {
            res = res.substring(1);
        }
        if (res.isBlank() || res.contains("..")) {
            throw new IllegalArgumentException("Invalid resource path: " + resource);
        }
        return res;
    }

    private static byte[] readResource(Plugin plugin, String res) {
        try (InputStream in = plugin.getResource(res)) {
            if (in == null) {
                throw new IllegalArgumentException("Resource '" + res + "' not found in " + plugin.getName() + " jar");
            }
            return in.readAllBytes();
        } catch (IOException e) {
            throw new IllegalArgumentException("Could not read resource '" + res + "' of " + plugin.getName(), e);
        }
    }

    private static void writeAtomically(Path target, String content) throws IOException {
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        Files.writeString(tmp, content, StandardCharsets.UTF_8);
        try {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static UpdateResult fail(Plugin plugin, Path target, String message) {
        plugin.getLogger().warning(message);
        return new UpdateResult(target, UpdateResult.Status.FAILED, List.of(), List.of(),
                Optional.empty(), Optional.of(message));
    }

    private static void log(Plugin plugin, String name, Merge merge) {
        StringBuilder sb = new StringBuilder("Updated ").append(name).append(':');
        if (!merge.added.isEmpty()) {
            sb.append(" added ").append(merge.added.size()).append(" key(s) ").append(summary(merge.added)).append(';');
        }
        if (!merge.removed.isEmpty()) {
            sb.append(" removed ").append(merge.removed.size()).append(" obsolete key(s) ")
                    .append(summary(merge.removed)).append(';');
        }
        if (merge.version != null) {
            sb.append(" version ").append(merge.version).append(';');
        }
        sb.setLength(sb.length() - 1);
        plugin.getLogger().info(sb.toString());
    }

    private static String summary(List<String> paths) {
        if (paths.size() <= LOG_LIMIT) {
            return paths.toString();
        }
        return paths.subList(0, LOG_LIMIT) + " +" + (paths.size() - LOG_LIMIT) + " more";
    }

    private static String display(Plugin plugin, Path target) {
        Path base = plugin.getDataFolder().toPath().toAbsolutePath().normalize();
        Path abs = target.toAbsolutePath().normalize();
        return abs.startsWith(base) ? base.relativize(abs).toString().replace('\\', '/') : abs.toString();
    }

    private static String firstLine(Exception e) {
        String msg = String.valueOf(e.getMessage());
        int nl = msg.indexOf('\n');
        return nl < 0 ? msg : msg.substring(0, nl);
    }
}
