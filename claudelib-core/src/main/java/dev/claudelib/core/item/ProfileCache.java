package dev.claudelib.core.item;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Resolves skull owners without blocking the main thread: online players are used directly,
 * offline names are completed asynchronously and cached (the next render shows the skin).
 */
public final class ProfileCache {

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    private static final Pattern NAME_PATTERN = Pattern.compile("[A-Za-z0-9_]{1,16}");

    private final Plugin plugin;
    private final Map<String, PlayerProfile> completed = new ConcurrentHashMap<>();
    private final Set<String> pending = ConcurrentHashMap.newKeySet();

    public ProfileCache(Plugin plugin) {
        this.plugin = plugin;
    }

    /** Profile for {@code name | uuid | texture:<base64> | url:<textures url>}, or null if unusable. */
    public PlayerProfile resolve(String spec) {
        String s = spec.trim();
        if (s.isEmpty()) {
            return null;
        }
        String lower = s.toLowerCase(Locale.ROOT);
        if (lower.startsWith("texture:")) {
            return textured(s.substring("texture:".length()).trim());
        }
        if (lower.startsWith("url:")) {
            String url = s.substring("url:".length()).trim();
            if (!url.startsWith("http")) {
                url = "https://textures.minecraft.net/texture/" + url;
            }
            String json = "{\"textures\":{\"SKIN\":{\"url\":\"" + url.replace("\"", "") + "\"}}}";
            return textured(Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8)));
        }
        if (UUID_PATTERN.matcher(s).matches()) {
            UUID id = UUID.fromString(s);
            Player online = Bukkit.getPlayer(id);
            return online != null ? online.getPlayerProfile() : cachedOrFetch(s, () -> Bukkit.createProfile(id));
        }
        if (!NAME_PATTERN.matcher(s).matches()) {
            return null;
        }
        Player online = Bukkit.getPlayerExact(s);
        if (online != null) {
            return online.getPlayerProfile();
        }
        return cachedOrFetch(lower, () -> Bukkit.createProfile(s));
    }

    /** A textured profile with a UUID derived from the texture so identical heads stack. */
    public static PlayerProfile textured(String base64) {
        UUID id = UUID.nameUUIDFromBytes(base64.getBytes(StandardCharsets.UTF_8));
        PlayerProfile profile = Bukkit.createProfile(id, null);
        profile.setProperty(new ProfileProperty("textures", base64));
        return profile;
    }

    private PlayerProfile cachedOrFetch(String key, java.util.function.Supplier<PlayerProfile> create) {
        PlayerProfile done = completed.get(key);
        if (done != null) {
            return done;
        }
        PlayerProfile profile = create.get();
        if (pending.add(key)) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                try {
                    PlayerProfile p = create.get();
                    if (p.complete(true)) {
                        completed.put(key, p);
                    }
                } catch (RuntimeException ignored) {
                    // offline mode / rate limited: keep the plain profile, do not retry
                }
            });
        }
        return profile;
    }
}
