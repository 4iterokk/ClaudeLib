package dev.claudelib.api.command;

import java.util.List;
import org.bukkit.command.CommandSender;

/**
 * Parses one command argument from text and suggests completions. Built-in types are in
 * {@link ArgumentTypes}; create your own with {@link ArgumentTypes#of} or by implementing this interface.
 *
 * <pre>{@code
 * ArgumentType<Kit> KIT = ArgumentTypes.of("kit",
 *         (sender, input) -> kits.find(input).orElseThrow(() -> new ArgumentParseException("<red>No kit " + input)),
 *         (sender, prefix) -> kits.names());
 * Argument<Kit> kit = Argument.of("kit", KIT);
 * }</pre>
 *
 * @param <T> parsed value type
 */
public interface ArgumentType<T> {

    /**
     * Type name for usage dumps, e.g. {@code integer}.
     *
     * <pre>{@code String n = ArgumentTypes.integer().name(); // "integer" }</pre>
     *
     * @return the name
     */
    String name();

    /**
     * Parses the input. Called on the main thread.
     *
     * <pre>{@code int n = ArgumentTypes.integer().parse(sender, "5"); }</pre>
     *
     * @param sender command sender
     * @param input  raw input (for {@link #greedy()} types: all remaining words joined with spaces)
     * @return parsed value, never {@code null}
     * @throws ArgumentParseException if the input is invalid
     */
    T parse(CommandSender sender, String input);

    /**
     * Tab completions for the current input. ClaudeLib filters them by prefix (case-insensitive) again.
     *
     * <pre>{@code List<String> s = ArgumentTypes.bool().suggest(sender, "t"); // ["true"] }</pre>
     *
     * @param sender command sender
     * @param prefix what the sender typed so far
     * @return candidates
     */
    default List<String> suggest(CommandSender sender, String prefix) {
        return List.of();
    }

    /**
     * Whether this type consumes the rest of the input (must be the last argument).
     *
     * <pre>{@code boolean g = ArgumentTypes.greedyString().greedy(); // true }</pre>
     *
     * @return {@code true} for greedy types
     */
    default boolean greedy() {
        return false;
    }
}
