package dev.claudelib.api.file;

import java.nio.file.Path;
import org.bukkit.plugin.Plugin;

/**
 * Keeps YAML files in a plugin's data folder up to date with the copies bundled in its jar: keys that
 * exist in the jar resource but are missing on disk are added (with their comments), while every value
 * the user changed is kept. Obtain it with {@code ClaudeLib.api().files()}.
 *
 * <p>Call it <b>before</b> loading the file, usually in {@code onEnable} and in your reload command:
 * <pre>{@code
 * FileUpdater files = ClaudeLib.api().files();
 * files.update(this, "config.yml");            // creates it if missing, else adds new keys
 * reloadConfig();                              // Bukkit's getConfig() now sees the new keys
 * files.update(this, "messages.yml");
 * files.update(this, "menus/kits.yml", UpdateOptions.builder().ignore("items").build());
 * }</pre>
 *
 * <p>Rules:
 * <ul>
 *   <li>Missing file: the resource is copied byte for byte (like {@code saveResource}).</li>
 *   <li>Existing file: user values always win; only missing keys are added, in the order of the jar copy.
 *       Lists and scalars are leaf values and are never merged. If types differ (user scalar vs default
 *       section) the user value is kept.</li>
 *   <li>The file is rewritten only when something changes; otherwise it is not touched at all.
 *       Rewriting keeps comments, but quoting/indentation are normalised by the YAML writer, so a
 *       {@code <file>.bak} copy is written first by default.</li>
 *   <li>Invalid YAML on disk is never overwritten: the result is {@link UpdateResult.Status#FAILED}
 *       and a warning is logged.</li>
 *   <li>Keys may contain dots; paths in {@link UpdateOptions} and {@link UpdateResult} use {@code .}
 *       as the separator.</li>
 * </ul>
 * Thread-safe and stateless; performs blocking file I/O, so call it at startup or from an async task.
 */
public interface FileUpdater {

    /**
     * Updates {@code <dataFolder>/<resource>} from the jar resource with {@link UpdateOptions#defaults()}.
     *
     * <pre>{@code ClaudeLib.api().files().update(this, "messages.yml"); }</pre>
     *
     * @param plugin   owning plugin (resource source, data folder and logger)
     * @param resource path inside the jar, also the path relative to the data folder, e.g. {@code "lang/en.yml"}
     * @return the result
     * @throws IllegalArgumentException if the jar has no such resource
     */
    UpdateResult update(Plugin plugin, String resource);

    /**
     * Updates {@code <dataFolder>/<resource>} from the jar resource.
     *
     * <pre>{@code
     * files.update(this, "config.yml", UpdateOptions.builder().versionKey("config-version").build());
     * }</pre>
     *
     * @param plugin   owning plugin
     * @param resource path inside the jar and relative to the data folder
     * @param options  update options
     * @return the result
     * @throws IllegalArgumentException if the jar has no such resource
     */
    UpdateResult update(Plugin plugin, String resource, UpdateOptions options);

    /**
     * Updates an arbitrary file from a jar resource, e.g. one default language file for several targets.
     *
     * <pre>{@code
     * Path de = getDataFolder().toPath().resolve("lang/de.yml");
     * files.update(this, "lang/en.yml", de, UpdateOptions.defaults());
     * }</pre>
     *
     * @param plugin   owning plugin
     * @param resource path inside the jar
     * @param target   file on disk to create or update
     * @param options  update options
     * @return the result
     * @throws IllegalArgumentException if the jar has no such resource
     */
    UpdateResult update(Plugin plugin, String resource, Path target, UpdateOptions options);
}
