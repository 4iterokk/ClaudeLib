package dev.claudelib.core.text;

/** A placeholder value is not a single plain word, so it must not be put into a privileged command. */
public final class UnsafeValueException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    UnsafeValueException(String message) {
        super(message, null, false, false);
    }
}
