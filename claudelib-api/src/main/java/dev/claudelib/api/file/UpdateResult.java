package dev.claudelib.api.file;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Outcome of a {@link FileUpdater} run. Never thrown away silently: ClaudeLib already logs changes and
 * failures to the owning plugin's logger, so checking the result is optional.
 *
 * <pre>{@code
 * UpdateResult r = ClaudeLib.api().files().update(this, "messages.yml");
 * if (r.status() == UpdateResult.Status.UPDATED) {
 *     getLogger().info("Added " + r.added().size() + " new messages");
 * }
 * }</pre>
 *
 * @param file    the file on disk
 * @param status  what happened
 * @param added   dot-separated paths of keys added from the defaults (top-most missing key only)
 * @param removed dot-separated paths of obsolete keys removed ({@link UpdateOptions#removeObsolete()})
 * @param backup  the backup written before rewriting, if any
 * @param error   failure description when {@link Status#FAILED} (invalid YAML, I/O error)
 */
public record UpdateResult(Path file, Status status, List<String> added, List<String> removed,
                           Optional<Path> backup, Optional<String> error) {

    public UpdateResult {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(status, "status");
        added = List.copyOf(added);
        removed = List.copyOf(removed);
        Objects.requireNonNull(backup, "backup");
        Objects.requireNonNull(error, "error");
    }

    /**
     * Whether the file on disk was created or rewritten.
     *
     * <pre>{@code if (result.changed()) reloadConfig(); }</pre>
     *
     * @return true for {@link Status#CREATED} and {@link Status#UPDATED}
     */
    public boolean changed() {
        return status == Status.CREATED || status == Status.UPDATED;
    }

    /**
     * Result status.
     *
     * <pre>{@code if (result.status() == UpdateResult.Status.FAILED) getLogger().warning(result.error().orElse("")); }</pre>
     */
    public enum Status {
        /** File did not exist; the default resource was copied verbatim. */
        CREATED,
        /** Missing keys were added and/or obsolete keys removed; the file was rewritten. */
        UPDATED,
        /** Nothing to do; the file was not touched. */
        UP_TO_DATE,
        /** File could not be read, parsed or written; it was not touched. See {@link UpdateResult#error()}. */
        FAILED
    }
}
