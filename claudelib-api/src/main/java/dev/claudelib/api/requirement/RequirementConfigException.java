package dev.claudelib.api.requirement;

/**
 * Thrown by a {@link RequirementFactory} when its YAML config is invalid.
 *
 * <pre>{@code throw new RequirementConfigException("'elo' must be a number"); }</pre>
 */
public class RequirementConfigException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * @param message what is wrong
     */
    public RequirementConfigException(String message) {
        super(message);
    }
}
