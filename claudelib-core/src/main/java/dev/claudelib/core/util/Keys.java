package dev.claudelib.core.util;

import dev.claudelib.api.menu.MenuId;
import java.util.Collection;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.bukkit.plugin.Plugin;

/** Key normalisation and "did you mean" suggestions. */
public final class Keys {

    private static final Pattern SIMPLE_KEY = Pattern.compile("[a-z0-9_-]+");
    private static final Pattern SPACES = Pattern.compile("\\s+");

    private Keys() {
    }

    /** Validates a simple registration key. */
    public static String requireSimple(String key) {
        if (key == null || !SIMPLE_KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("Invalid key '" + key + "', expected [a-z0-9_-]+");
        }
        return key;
    }

    /** {@code plugin namespace + ":" + key}. */
    public static String namespaced(Plugin owner, String key) {
        return MenuId.namespace(owner) + ":" + key;
    }

    /** Lower-cases, trims and collapses whitespace (requirement types may contain spaces). */
    public static String normalize(String type) {
        return SPACES.matcher(type.trim().toLowerCase(Locale.ROOT)).replaceAll(" ");
    }

    /** Closest candidate within a sensible edit distance. */
    public static Optional<String> suggest(String input, Collection<String> candidates) {
        String best = null;
        int bestDistance = Integer.MAX_VALUE;
        String needle = input.toLowerCase(Locale.ROOT);
        for (String c : candidates) {
            int d = levenshtein(needle, c.toLowerCase(Locale.ROOT));
            if (d < bestDistance) {
                bestDistance = d;
                best = c;
            }
        }
        if (best == null) {
            return Optional.empty();
        }
        int limit = Math.max(2, needle.length() / 3);
        return bestDistance <= limit ? Optional.of(best) : Optional.empty();
    }

    /** Hint text {@code did you mean 'x'?}, or empty. */
    public static Optional<String> didYouMean(String input, Collection<String> candidates) {
        return suggest(input, candidates).map(s -> "did you mean '" + s + "'?");
    }

    public static int levenshtein(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] t = prev;
            prev = cur;
            cur = t;
        }
        return prev[b.length()];
    }
}
