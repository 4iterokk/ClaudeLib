package dev.claudelib.core.util;

import java.util.Locale;
import java.util.Optional;
import net.kyori.adventure.key.InvalidKeyException;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;

/** Parses {@code "key [volume] [pitch]"} sound strings. */
public final class Sounds {

    private Sounds() {
    }

    public static Optional<Sound> parse(String spec) {
        if (spec == null || spec.isBlank()) {
            return Optional.empty();
        }
        String[] parts = spec.trim().split("\\s+");
        try {
            String raw = parts[0].toLowerCase(Locale.ROOT);
            // Accept Bukkit enum style names too: ENTITY_PLAYER_LEVELUP -> entity.player.levelup is ambiguous,
            // so only keys with dots or a namespace are accepted.
            Key key = Key.key(raw);
            float volume = parts.length > 1 ? Float.parseFloat(parts[1]) : 1f;
            float pitch = parts.length > 2 ? Float.parseFloat(parts[2]) : 1f;
            return Optional.of(Sound.sound(key, Sound.Source.MASTER, volume, pitch));
        } catch (InvalidKeyException | NumberFormatException e) {
            return Optional.empty();
        }
    }
}
