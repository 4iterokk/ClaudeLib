package dev.trellis.api;

import org.bukkit.Bukkit;

/**
 * Static entry point to Trellis.
 *
 * <pre>{@code
 * MenuService menus = Trellis.api().menus();
 * menus.open(player, MenuId.of(this, "kits"));
 * }</pre>
 *
 * Your plugin must declare {@code depend: [Trellis]} in its {@code plugin.yml}.
 */
public final class Trellis {

    private Trellis() {
    }

    /**
     * Returns the running Trellis API.
     *
     * <pre>{@code TrellisApi api = Trellis.api(); }</pre>
     *
     * @return the API instance
     * @throws IllegalStateException if Trellis is not enabled
     */
    public static TrellisApi api() {
        TrellisApi api = Bukkit.getServicesManager().load(TrellisApi.class);
        if (api == null) {
            throw new IllegalStateException(
                    "Trellis is not enabled. Add 'depend: [Trellis]' to your plugin.yml.");
        }
        return api;
    }

    /**
     * Whether Trellis is enabled right now.
     *
     * <pre>{@code if (Trellis.isAvailable()) { Trellis.api().menus().open(player, id); } }</pre>
     *
     * @return {@code true} if {@link #api()} will succeed
     */
    public static boolean isAvailable() {
        return Bukkit.getServicesManager().load(TrellisApi.class) != null;
    }
}
