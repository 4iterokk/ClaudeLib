package dev.claudelib.core.config;

import dev.claudelib.api.menu.TextFormat;
import java.util.Locale;
import java.util.logging.Logger;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * Typed view of {@code config.yml}.
 *
 * @param allowOpAction      enables the {@code [op]} action
 * @param defaultTextFormat  format for menus without {@code text_format}
 * @param clickCooldownTicks global per-player click cooldown
 * @param reopenOnReload     reopen menus after {@code /claudelib reload}
 * @param debug              verbose logging
 */
public record CoreConfig(boolean allowOpAction, TextFormat defaultTextFormat, int clickCooldownTicks,
                         boolean reopenOnReload, boolean debug) {

    public static CoreConfig defaults() {
        return new CoreConfig(false, TextFormat.AUTO, 2, true, false);
    }

    public static CoreConfig from(FileConfiguration cfg, Logger logger) {
        TextFormat format = TextFormat.AUTO;
        String raw = cfg.getString("default-text-format", "auto").trim().toLowerCase(Locale.ROOT);
        switch (raw) {
            case "auto" -> format = TextFormat.AUTO;
            case "minimessage", "mini_message" -> format = TextFormat.MINIMESSAGE;
            case "legacy" -> format = TextFormat.LEGACY;
            default -> logger.warning("config.yml: unknown default-text-format '" + raw + "', using auto");
        }
        return new CoreConfig(
                cfg.getBoolean("allow-op-action", false),
                format,
                Math.max(0, cfg.getInt("click-cooldown-ticks", 2)),
                cfg.getBoolean("reopen-on-reload", true),
                cfg.getBoolean("debug", false));
    }
}
