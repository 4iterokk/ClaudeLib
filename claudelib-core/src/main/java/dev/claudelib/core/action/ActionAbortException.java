package dev.claudelib.core.action;

/**
 * Thrown by a built-in action that failed in a way that must stop the rest of its action list
 * (a payment that did not go through, an unsafe command). Expected: caught by the action runner.
 */
public final class ActionAbortException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public ActionAbortException(String message) {
        super(message, null, false, false);
    }
}
