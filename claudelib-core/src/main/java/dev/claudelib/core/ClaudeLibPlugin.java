package dev.claudelib.core;

import dev.claudelib.api.ClaudeLibApi;
import dev.claudelib.api.menu.CloseReason;
import dev.claudelib.core.action.BuiltinActions;
import dev.claudelib.core.command.ClaudeLibCommand;
import dev.claudelib.core.config.CoreConfig;
import dev.claudelib.core.config.Messages;
import dev.claudelib.core.file.FileUpdaterImpl;
import dev.claudelib.core.listener.HologramListener;
import dev.claudelib.core.listener.MenuListener;
import dev.claudelib.core.listener.SafetyListener;
import java.util.Objects;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/** The ClaudeLib plugin. */
// Not final: MockBukkit proxies the main class in tests.
public class ClaudeLibPlugin extends JavaPlugin {

    private Core core;

    @Override
    public void onEnable() {
        updateFiles();
        core = new Core(this, CoreConfig.from(getConfig(), getLogger()), Messages.load(this));
        Bukkit.getServicesManager().register(ClaudeLibApi.class, core, this, ServicePriority.Normal);
        Bukkit.getPluginManager().registerEvents(new MenuListener(core), this);
        Bukkit.getPluginManager().registerEvents(new SafetyListener(core), this);
        Bukkit.getPluginManager().registerEvents(new HologramListener(core.holograms()), this);
        Bukkit.getMessenger().registerOutgoingPluginChannel(this, BuiltinActions.BUNGEE_CHANNEL);

        ClaudeLibCommand command = new ClaudeLibCommand(core);
        PluginCommand pc = Objects.requireNonNull(getCommand("claudelib"), "claudelib command missing in plugin.yml");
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

    /** Creates config.yml / messages.yml or adds keys introduced by newer ClaudeLib versions. */
    private void updateFiles() {
        FileUpdaterImpl.INSTANCE.update(this, "config.yml");
        FileUpdaterImpl.INSTANCE.update(this, "messages.yml");
        reloadConfig();
    }

    public Core core() {
        return core;
    }
}
