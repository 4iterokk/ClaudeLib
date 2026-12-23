package dev.claudelib.core.item;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Resolves skull owners without blocking the main thread: online players are used directly,
 * offline names are completed asynchronously and cached (the next render shows the skin). Lookups are
 * rate limited and the caches bounded, because names may be typed by players.
 */
public final class ProfileCache {

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    private static final Pattern NAME_PATTERN = Pattern.compile("[A-Za-z0-9_]{1,16}");

    /** Lookups allowed at once and afterwards one per {@link #MILLIS_PER_LOOKUP}. */
    static final int BURST = 100;
    static final long MILLIS_PER_LOOKUP = 1000;
    static final long RETRY_MILLIS = 10 * 60 * 1000;
    static final int CACHE_LIMIT = 2000;
    private static final int MAX_WORKERS = 2;

    private final Plugin plugin;
    private final Executor async;
    private final Predicate<PlayerProfile> completer;
    private final LongSupplier clock;

    private final Object lock = new Object();
    private final Map<String, PlayerProfile> completed = lru();
    /** Lookups without a result and when they may be tried again. */
    private final Map<String, Long> failed = lru();
    private final Set<String> pending = new HashSet<>();
    private final Queue<Lookup> queue = new ArrayDeque<>();
    private int workers;
    private double tokens = BURST;
    private long refilledAt;

    public ProfileCache(Plugin plugin) {
        this(plugin, task -> Bukkit.getScheduler().runTaskAsynchronously(plugin, task), p -> p.complete(true),
                System::currentTimeMillis);
    }

    /** @param completer blocking lookup, run by {@code async}; returns whether the profile is complete */
    ProfileCache(Plugin plugin, Executor async, Predicate<PlayerProfile> completer, LongSupplier clock) {
        this.plugin = plugin;
        this.async = async;
        this.completer = completer;
        this.clock = clock;
        this.refilledAt = clock.getAsLong();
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

    private PlayerProfile cachedOrFetch(String key, Supplier<PlayerProfile> create) {
        synchronized (lock) {
            PlayerProfile done = completed.get(key);
            if (done != null) {
                return done;
            }
            Long retryAt = failed.get(key);
            boolean lookUp = (retryAt == null || retryAt <= clock.getAsLong()) && !pending.contains(key) && takeToken();
            if (lookUp) {
                failed.remove(key);
                pending.add(key);
                queue.add(new Lookup(key, create));
                if (workers < MAX_WORKERS) {
                    workers++;
                    async.execute(this::work);
                }
            }
        }
        return create.get();
    }

    /** Token bucket: names can come from players ({@code /profile <name>}), Mojang's request limit is shared. */
    private boolean takeToken() {
        long now = clock.getAsLong();
        tokens = Math.min(BURST, tokens + Math.max(0, now - refilledAt) / (double) MILLIS_PER_LOOKUP);
        refilledAt = now;
        if (tokens < 1) {
            return false; // not remembered: a later render asks again
        }
        tokens--;
        return true;
    }

    /** Async worker: completes queued profiles until none are left. */
    private void work() {
        while (true) {
            Lookup next;
            synchronized (lock) {
                next = plugin.isEnabled() ? queue.poll() : null;
                if (next == null) {
                    workers--;
                    return;
                }
            }
            PlayerProfile profile = null;
            try {
                PlayerProfile p = next.create().get();
                if (completer.test(p)) {
                    profile = p;
                }
            } catch (RuntimeException ignored) {
                // offline mode / rate limited: keep the plain profile for a while
            }
            synchronized (lock) {
                pending.remove(next.key());
                if (profile != null) {
                    completed.put(next.key(), profile);
                } else {
                    failed.put(next.key(), clock.getAsLong() + RETRY_MILLIS);
                }
            }
        }
    }

    private record Lookup(String key, Supplier<PlayerProfile> create) {
    }

    /** Least recently used entries are dropped beyond {@link #CACHE_LIMIT}. */
    private static <V> Map<String, V> lru() {
        return new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, V> eldest) {
                return size() > CACHE_LIMIT;
            }
        };
    }
}
