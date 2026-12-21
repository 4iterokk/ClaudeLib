package dev.trellis.api.command;

import java.util.Collection;
import java.util.Optional;
import org.bukkit.plugin.Plugin;

/**
 * Registers {@link TrellisCommand}s on the server. Obtain it with {@code Trellis.api().commands()}.
 * Main thread only. A plugin's commands are unregistered automatically when it disables.
 *
 * <pre>{@code
 * CommandService commands = Trellis.api().commands();
 * commands.register(TrellisCommand.builder(this, "spawn").playerOnly().executes(ctx -> spawn(ctx.player())).build());
 * commands.find(this, "spawn").ifPresent(c -> getLogger().info("registered " + c.name()));
 * commands.unregister(this, "spawn");
 * }</pre>
 */
public interface CommandService {

    /**
     * Registers a command. A command of the same owner and name is replaced. If another plugin already
     * owns the label, the command stays reachable as {@code /<owner>:<name>} and a warning is logged.
     *
     * <pre>{@code commands.register(definition); }</pre>
     *
     * @param command root command from {@link TrellisCommand#builder}
     * @return the same command
     */
    TrellisCommand register(TrellisCommand command);

    /**
     * Unregisters a command.
     *
     * <pre>{@code commands.unregister(this, "spawn"); }</pre>
     *
     * @param owner owning plugin
     * @param name  command name
     * @return whether it was registered
     */
    boolean unregister(Plugin owner, String name);

    /**
     * Unregisters all commands of a plugin.
     *
     * <pre>{@code commands.unregisterAll(this); }</pre>
     *
     * @param owner owning plugin
     */
    void unregisterAll(Plugin owner);

    /**
     * Finds a registered command.
     *
     * <pre>{@code commands.find(this, "duel").ifPresent(...); }</pre>
     *
     * @param owner owning plugin
     * @param name  command name
     * @return the command
     */
    Optional<TrellisCommand> find(Plugin owner, String name);

    /**
     * Commands of a plugin.
     *
     * <pre>{@code commands.all(this).forEach(c -> getLogger().info(c.name())); }</pre>
     *
     * @param owner owning plugin
     * @return unmodifiable snapshot
     */
    Collection<TrellisCommand> all(Plugin owner);

    /**
     * Commands of every plugin.
     *
     * <pre>{@code int count = commands.all().size(); }</pre>
     *
     * @return unmodifiable snapshot
     */
    Collection<TrellisCommand> all();
}
