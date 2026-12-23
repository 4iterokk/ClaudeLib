package me.clip.placeholderapi;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.entity.Player;

/** Test stub of PlaceholderAPI's entry point (the real one is not on the test classpath); records every request. */
public final class PlaceholderAPI {

    public static final List<String> CALLS = new ArrayList<>();

    private PlaceholderAPI() {
    }

    public static String setPlaceholders(Player player, String text) {
        CALLS.add(text);
        return switch (text) {
            case "%secret_value%" -> "LEAKED";
            case "%test_two%" -> "diamond 64";
            case "%test_nested%" -> "%secret_value%";
            case "%stats_wins_Bob%" -> "7";
            default -> text;
        };
    }
}
