package dev.claudelib.api.command;

import java.util.List;
import java.util.Optional;

/**
 * Thrown by {@link ArgumentType#parse} when the input is invalid. Either carries text (sent as is,
 * colorized) or a message key resolved as {@code command-<key>} in ClaudeLib's {@code messages.yml},
 * where {@code <argument>} and {@code <input>} are always available.
 *
 * <pre>{@code
 * ArgumentType<Arena> ARENA = ArgumentTypes.of("arena", (sender, input) -> arenas.find(input)
 *         .orElseThrow(() -> new ArgumentParseException("<red>No arena named " + input)),
 *         (sender, prefix) -> arenas.names());
 * }</pre>
 */
public class ArgumentParseException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient String text;
    private final transient String key;
    private final transient List<String> placeholders;

    /**
     * Error with text that is colorized before sending.
     *
     * <pre>{@code throw new ArgumentParseException("<red>Unknown kit " + input); }</pre>
     *
     * @param text message
     */
    public ArgumentParseException(String text) {
        super(text);
        this.text = text;
        this.key = null;
        this.placeholders = List.of();
    }

    private ArgumentParseException(String key, List<String> placeholders) {
        super(key);
        this.text = null;
        this.key = key;
        this.placeholders = placeholders;
    }

    /**
     * Error resolved from {@code messages.yml} key {@code command-<key>}.
     *
     * <pre>{@code throw ArgumentParseException.key("invalid-number", "input", input); }</pre>
     *
     * @param key          key without the {@code command-} prefix
     * @param placeholders name/value pairs inserted unparsed
     * @return the exception
     */
    public static ArgumentParseException key(String key, String... placeholders) {
        return new ArgumentParseException(key, List.of(placeholders));
    }

    /**
     * Text, if constructed with text.
     *
     * <pre>{@code ex.text().ifPresent(System.out::println); }</pre>
     *
     * @return the text
     */
    public Optional<String> text() {
        return Optional.ofNullable(text);
    }

    /**
     * Message key without the {@code command-} prefix, if constructed with {@link #key}.
     *
     * <pre>{@code ex.key().ifPresent(System.out::println); }</pre>
     *
     * @return the key
     */
    public Optional<String> key() {
        return Optional.ofNullable(key);
    }

    /**
     * Placeholder name/value pairs for {@link #key()}.
     *
     * <pre>{@code List<String> pairs = ex.placeholders(); }</pre>
     *
     * @return unmodifiable list
     */
    public List<String> placeholders() {
        return placeholders;
    }
}
