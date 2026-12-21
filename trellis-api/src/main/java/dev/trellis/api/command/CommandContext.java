package dev.trellis.api.command;

import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Everything a {@link CommandHandler} needs: sender, parsed arguments and reply helpers.
 *
 * <pre>{@code
 * .executes(ctx -> {
 *     Player target = ctx.get(TARGET);
 *     int amount = ctx.get(AMOUNT);
 *     if (amount > 10 && !ctx.sender().hasPermission("shop.bulk")) {
 *         ctx.fail("<red>You can buy at most 10.");
 *     }
 *     ctx.reply("<green>Gave " + amount + " to " + target.getName());
 * })
 * }</pre>
 */
public interface CommandContext {

    /** @return who ran the command */
    CommandSender sender();

    /**
     * The sender as a player.
     *
     * <pre>{@code Player p = ctx.player(); }</pre>
     *
     * @return the player
     * @throws CommandException with the {@code command-players-only} message if the sender is not a player
     */
    Player player();

    /** @return plugin that owns the command */
    Plugin plugin();

    /** @return the command node being executed (a subcommand for {@code /duel accept}) */
    TrellisCommand command();

    /** @return label the sender typed ({@code duel} or an alias such as {@code d}) */
    String label();

    /** @return all raw words after the label, including subcommand names */
    List<String> rawArgs();

    /** @return usage of this node, e.g. {@code /duel challenge <target> [rounds]} */
    String usage();

    /**
     * Value of an argument of this node (parsed or default).
     *
     * <pre>{@code Player target = ctx.get(TARGET); }</pre>
     *
     * @param argument argument of this node
     * @param <T>      value type
     * @return value
     * @throws IllegalArgumentException if the argument does not belong to this node
     * @throws IllegalStateException    if it is optional without default and was omitted; use {@link #find(Argument)}
     */
    <T> T get(Argument<T> argument);

    /**
     * Value of an argument if given or defaulted.
     *
     * <pre>{@code ctx.find(TARGET).ifPresentOrElse(t -> heal(t), () -> heal(ctx.player())); }</pre>
     *
     * @param argument argument of this node
     * @param <T>      value type
     * @return value
     * @throws IllegalArgumentException if the argument does not belong to this node
     */
    <T> Optional<T> find(Argument<T> argument);

    /**
     * Value by argument name.
     *
     * <pre>{@code Player target = ctx.get("target", Player.class); }</pre>
     *
     * @param name argument name
     * @param type value class
     * @param <T>  value type
     * @return value
     * @throws IllegalArgumentException if no such argument or the type does not match
     * @throws IllegalStateException    if it was omitted without a default
     */
    <T> T get(String name, Class<T> type);

    /**
     * Value by argument name, if present.
     *
     * <pre>{@code Optional<Integer> amount = ctx.find("amount", Integer.class); }</pre>
     *
     * @param name argument name
     * @param type value class
     * @param <T>  value type
     * @return value
     * @throws IllegalArgumentException if no such argument or the type does not match
     */
    <T> Optional<T> find(String name, Class<T> type);

    /**
     * Whether a flag was given (a switch set, or a value flag with a value).
     *
     * <pre>{@code boolean silent = ctx.has(SILENT); // /ban Steve griefing -silent }</pre>
     *
     * @param flag flag of this node
     * @return {@code true} if present
     * @throws IllegalArgumentException if the flag does not belong to this node
     */
    boolean has(Flag<?> flag);

    /**
     * Value of a flag ({@code true} for a set switch).
     *
     * <pre>{@code int days = ctx.find(DAYS).orElse(30); // -days:7 }</pre>
     *
     * @param flag flag of this node
     * @param <T>  value type
     * @return value, empty when not given
     * @throws IllegalArgumentException if the flag does not belong to this node
     */
    <T> Optional<T> find(Flag<T> flag);

    /**
     * Sends colorized text (MiniMessage, {@code &} codes and hex mixed) to the sender.
     *
     * <pre>{@code ctx.reply("&aDone! <gray>(" + count + " items)"); }</pre>
     *
     * @param text text
     */
    void reply(String text);

    /**
     * Sends a component to the sender.
     *
     * <pre>{@code ctx.reply(Component.text("Done")); }</pre>
     *
     * @param message message
     */
    void reply(Component message);

    /**
     * Stops the command and sends colorized text to the sender. Always throws.
     *
     * <pre>{@code if (balance < price) ctx.fail("<red>Not enough money."); }</pre>
     *
     * @param text error text
     * @throws CommandException always
     */
    void fail(String text);

    /**
     * Sends this node's usage ({@code command-usage} message).
     *
     * <pre>{@code if (ctx.rawArgs().isEmpty()) { ctx.sendUsage(); return; } }</pre>
     */
    void sendUsage();

    /**
     * Sends the generated help of this node: its usage and subcommands the sender can use.
     *
     * <pre>{@code TrellisCommand.builder(this, "duel").executes(CommandContext::sendHelp) }</pre>
     */
    void sendHelp();
}
