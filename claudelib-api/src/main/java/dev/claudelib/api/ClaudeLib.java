package dev.claudelib.api;

import org.bukkit.Bukkit;

/**
 * Static entry point to ClaudeLib.
 *
 * <pre>{@code
 * MenuService menus = ClaudeLib.api().menus();
 * menus.open(player, MenuId.of(this, "kits"));
 * }</pre>
 *
 * Your plugin must declare {@code depend: [ClaudeLib]} in its {@code plugin.yml}.
 */
public final class ClaudeLib {

    private ClaudeLib() {
    }

    /**
     * Returns the running ClaudeLib API.
     *
     * <pre>{@code ClaudeLibApi api = ClaudeLib.api(); }</pre>
     *
     * @return the API instance
     * @throws IllegalStateException if ClaudeLib is not enabled
     */
    public static ClaudeLibApi api() {
        ClaudeLibApi api = Bukkit.getServicesManager().load(ClaudeLibApi.class);
        if (api == null) {
            throw new IllegalStateException(
                    "ClaudeLib is not enabled. Add 'depend: [ClaudeLib]' to your plugin.yml.");
        }
        return api;
    }

    /**
     * Whether ClaudeLib is enabled right now.
     *
     * <pre>{@code if (ClaudeLib.isAvailable()) { ClaudeLib.api().menus().open(player, id); } }</pre>
     *
     * @return {@code true} if {@link #api()} will succeed
     */
    public static boolean isAvailable() {
        return Bukkit.getServicesManager().load(ClaudeLibApi.class) != null;
    }
}
