package dev.claudelib.core.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;

/** Helpers for dynamic CommandMap registration. */
public final class CommandMaps {

    private CommandMaps() {
    }

    /** Removes every label mapped to {@code cmd} and unregisters it. */
    public static void remove(Command cmd, Logger logger) {
        CommandMap map = Bukkit.getCommandMap();
        Map<String, Command> known = map.getKnownCommands();
        // Some forks (e.g. Leaf) return a map whose iterators don't support remove(),
        // so collect the keys first and remove them via Map#remove.
        List<String> keys = new ArrayList<>();
        for (Map.Entry<String, Command> e : known.entrySet()) {
            if (e.getValue() == cmd) {
                keys.add(e.getKey());
            }
        }
        for (String key : keys) {
            try {
                known.remove(key, cmd);
            } catch (UnsupportedOperationException ex) {
                logger.fine("Could not remove command /" + key + ": " + ex);
            }
        }
        cmd.unregister(map);
    }
}
