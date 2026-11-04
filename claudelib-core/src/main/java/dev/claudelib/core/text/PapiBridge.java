package dev.claudelib.core.text;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Optional PlaceholderAPI bridge. The PAPI class is only touched when the plugin is enabled. */
public final class PapiBridge {

    public boolean available() {
        return Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI");
    }

    public String apply(Player player, String text) {
        if (!available()) {
            return text;
        }
        try {
            return Hook.apply(player, text);
        } catch (LinkageError e) {
            return text;
        }
    }

    private static final class Hook {
        static String apply(Player player, String text) {
            return me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, text);
        }
    }
}
