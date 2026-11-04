package dev.claudelib.api.menu;

import java.util.Objects;
import java.util.Optional;

/**
 * A problem found while loading a menu. {@link #toString()} prints {@code SEVERITY file:line path: message (hint)}.
 *
 * <pre>{@code result.errors().forEach(e -> getLogger().warning(e.toString())); }</pre>
 *
 * @param file     file name (or menu id for Java menus)
 * @param line     1-based line, 0 if unknown
 * @param path     YAML path such as {@code items.close.slot}
 * @param severity severity
 * @param message  what is wrong
 * @param hint     how to fix it
 */
public record ConfigError(String file, int line, String path, Severity severity, String message,
                          Optional<String> hint) {

    public ConfigError {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(severity, "severity");
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(hint, "hint");
    }

    /**
     * Severity of a {@link ConfigError}.
     *
     * <pre>{@code if (e.severity() == Severity.ERROR) ... }</pre>
     */
    public enum Severity {
        /** Something was skipped (an item, or the whole menu). */
        ERROR,
        /** Loaded, but probably not what was intended. */
        WARNING
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(severity).append(' ').append(file);
        if (line > 0) {
            sb.append(':').append(line);
        }
        if (!path.isEmpty()) {
            sb.append(' ').append(path);
        }
        sb.append(": ").append(message);
        hint.ifPresent(h -> sb.append(" (").append(h).append(')'));
        return sb.toString();
    }
}
