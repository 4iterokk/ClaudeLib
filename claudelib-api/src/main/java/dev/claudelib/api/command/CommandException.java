package dev.claudelib.api.command;

import java.util.Optional;
import net.kyori.adventure.text.Component;

/**
 * Stops a command and sends a message to its sender. Text is parsed like everywhere in ClaudeLib
 * (MiniMessage, {@code &} codes and hex mixed).
 *
 * <pre>{@code
 * if (arena.isFull()) {
 *     throw new CommandException("<red>Arena " + arena.name() + " is full.");
 * }
 * }</pre>
 */
public class CommandException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient String text;
    private final transient Component component;

    /**
     * Error with text that is colorized before sending.
     *
     * <pre>{@code throw new CommandException("&cNot enough coins."); }</pre>
     *
     * @param text message
     */
    public CommandException(String text) {
        super(text);
        this.text = text;
        this.component = null;
    }

    /**
     * Error with a ready component.
     *
     * <pre>{@code throw new CommandException(Component.text("Nope", NamedTextColor.RED)); }</pre>
     *
     * @param component message
     */
    public CommandException(Component component) {
        super(String.valueOf(component));
        this.text = null;
        this.component = component;
    }

    /**
     * Raw text, if constructed with a string.
     *
     * <pre>{@code ex.text().ifPresent(System.out::println); }</pre>
     *
     * @return the text
     */
    public Optional<String> text() {
        return Optional.ofNullable(text);
    }

    /**
     * Component, if constructed with one.
     *
     * <pre>{@code ex.component().ifPresent(sender::sendMessage); }</pre>
     *
     * @return the component
     */
    public Optional<Component> component() {
        return Optional.ofNullable(component);
    }
}
