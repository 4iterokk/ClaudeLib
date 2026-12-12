package dev.claudelib.api.command;

import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;

/**
 * Who may run a command node.
 *
 * <pre>{@code ClaudeCommand.sub("accept").senders(SenderType.PLAYER).executes(ctx -> accept(ctx.player())); }</pre>
 */
public enum SenderType {
    /** Players, console, command blocks... */
    ANY,
    /** Players only ({@code command-players-only} message otherwise). */
    PLAYER,
    /** The server console only ({@code command-console-only} message otherwise). */
    CONSOLE;

    /**
     * Whether {@code sender} is allowed.
     *
     * <pre>{@code if (SenderType.PLAYER.allows(sender)) { ... } }</pre>
     *
     * @param sender sender
     * @return {@code true} if the sender matches
     */
    public boolean allows(CommandSender sender) {
        return switch (this) {
            case ANY -> true;
            case PLAYER -> sender instanceof Player;
            case CONSOLE -> sender instanceof ConsoleCommandSender;
        };
    }
}
