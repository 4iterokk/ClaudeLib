package dev.claudelib.api.command;

/**
 * Runs a command node. Called on the main thread after permission, sender type, argument and cooldown
 * checks have passed. Throw {@link CommandException} (or call {@link CommandContext#fail(String)}) to
 * send an error to the sender.
 *
 * <pre>{@code
 * CommandHandler heal = ctx -> {
 *     Player target = ctx.get(TARGET);
 *     target.setHealth(20);
 *     ctx.reply("<green>Healed " + target.getName());
 * };
 * }</pre>
 */
@FunctionalInterface
public interface CommandHandler {

    /**
     * Executes the command.
     *
     * <pre>{@code ctx -> ctx.reply("<gray>Pong!") }</pre>
     *
     * @param ctx parsed arguments, sender and helpers
     */
    void execute(CommandContext ctx);
}
