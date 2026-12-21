package dev.trellis.core;

import dev.trellis.api.TrellisApi;
import dev.trellis.api.menu.CloseReason;
import dev.trellis.core.action.BuiltinActions;
import dev.trellis.core.command.TrellisAdminCommand;
import dev.trellis.core.config.CoreConfig;
import dev.trellis.core.config.Messages;
import dev.trellis.core.file.FileUpdaterImpl;
import dev.trellis.core.listener.HologramListener;
import dev.trellis.core.listener.MenuListener;
import dev.trellis.core.listener.SafetyListener;
import java.util.Objects;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/** The Trellis plugin. */
// Not final: MockBukkit proxies the main class in tests.
public class TrellisPlugin extends JavaPlugin {

    private Core core;

    @Override
    public void onEnable() {
        updateFiles();
        core = new Core(this, CoreConfig.from(getConfig(), getLogger()), Messages.load(this));
        Bukkit.getServicesManager().register(TrellisApi.class, core, this, ServicePriority.Normal);
        Bukkit.getPluginManager().registerEvents(new MenuListener(core), this);
        Bukkit.getPluginManager().registerEvents(new SafetyListener(core), this);
        Bukkit.getPluginManager().registerEvents(new HologramListener(core.holograms()), this);
        Bukkit.getMessenger().registerOutgoingPluginChannel(this, BuiltinActions.BUNGEE_CHANNEL);

        TrellisAdminCommand command = new TrellisAdminCommand(core);
        PluginCommand pc = Objects.requireNonNull(getCommand("trellis"), "trellis command missing in plugin.yml");
        pc.setExecutor(command);
        pc.setTabCompleter(command);
    }

    @Override
    public void onDisable() {
        if (core != null) {
            core.menus().closeAll(CloseReason.DISABLE);
            core.animations().shutdown();
            core.holograms().shutdown();
            core.particles().shutdown();
            core.menus().commands().unregisterAll();
            core.commands().unregisterAll();
            core.displays().clear();
        }
        Bukkit.getServicesManager().unregisterAll(this);
        Bukkit.getMessenger().unregisterOutgoingPluginChannel(this);
        core = null;
    }

    /** Reloads config.yml and messages.yml. */
    public void reloadSettings() {
        updateFiles();
        core.reloadConfig(CoreConfig.from(getConfig(), getLogger()), Messages.load(this));
    }

    /** Creates config.yml / messages.yml or adds keys introduced by newer Trellis versions. */
    private void updateFiles() {
        FileUpdaterImpl.INSTANCE.update(this, "config.yml");
        FileUpdaterImpl.INSTANCE.update(this, "messages.yml");
        reloadConfig();
    }

    public Core core() {
        return core;
    }
}
