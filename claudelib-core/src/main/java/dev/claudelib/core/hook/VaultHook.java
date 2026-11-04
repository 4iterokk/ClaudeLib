package dev.claudelib.core.hook;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Optional Vault economy bridge; Vault classes are only touched when Vault is enabled. */
public final class VaultHook {

    public boolean available() {
        if (!Bukkit.getPluginManager().isPluginEnabled("Vault")) {
            return false;
        }
        try {
            return Eco.provider() != null;
        } catch (LinkageError e) {
            return false;
        }
    }

    public boolean has(Player player, double amount) {
        return available() && Eco.provider().has(player, amount);
    }

    public boolean give(Player player, double amount) {
        return available() && Eco.provider().depositPlayer(player, amount).transactionSuccess();
    }

    public boolean take(Player player, double amount) {
        return available() && Eco.provider().withdrawPlayer(player, amount).transactionSuccess();
    }

    private static final class Eco {
        static net.milkbowl.vault.economy.Economy provider() {
            var reg = Bukkit.getServicesManager().getRegistration(net.milkbowl.vault.economy.Economy.class);
            return reg == null ? null : reg.getProvider();
        }
    }
}
