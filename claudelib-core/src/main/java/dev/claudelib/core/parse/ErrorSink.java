package dev.claudelib.core.parse;

import dev.claudelib.api.menu.ConfigError;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Collects {@link ConfigError}s for one file. */
public final class ErrorSink {

    private final String file;
    private final List<ConfigError> errors = new ArrayList<>();
    private int errorCount;

    public ErrorSink(String file) {
        this.file = file;
    }

    public void error(String path, int line, String message, String hint) {
        errors.add(new ConfigError(file, line, path, ConfigError.Severity.ERROR, message, Optional.ofNullable(hint)));
        errorCount++;
    }

    public void errorOpt(String path, int line, String message, Optional<String> hint) {
        error(path, line, message, hint.orElse(null));
    }

    public void warn(String path, int line, String message, String hint) {
        errors.add(new ConfigError(file, line, path, ConfigError.Severity.WARNING, message, Optional.ofNullable(hint)));
    }

    public void warnOpt(String path, int line, String message, Optional<String> hint) {
        warn(path, line, message, hint.orElse(null));
    }

    /** Number of ERROR entries so far (used to detect failures inside a scope). */
    public int errorCount() {
        return errorCount;
    }

    public List<ConfigError> errors() {
        return List.copyOf(errors);
    }

    public String file() {
        return file;
    }
}
