package dev.claudelib.core.config;

import java.io.File;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import dev.claudelib.core.text.Colors;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

/** {@code messages.yml} (MiniMessage, legacy {@code &} and hex codes). Values are inserted with {@code <name>} placeholders, unparsed. */
public final class Messages {

    private final YamlConfiguration config;

    private Messages(YamlConfiguration config) {
        this.config = config;
    }

    public static Messages load(Plugin plugin) {
        File file = new File(plugin.getDataFolder(), "messages.yml");
        if (!file.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        var stream = plugin.getResource("messages.yml");
        if (stream != null) {
            try (Reader r = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                cfg.setDefaults(YamlConfiguration.loadConfiguration(r));
            } catch (java.io.IOException ignored) {
                // defaults are optional
            }
        }
        return new Messages(cfg);
    }

    public Component get(String key, String... placeholders) {
        String raw = config.getString(key, "<red>Missing message: " + key);
        String prefix = config.getString("prefix", "");
        List<TagResolver> resolvers = new ArrayList<>();
        resolvers.add(Placeholder.parsed("prefix", Colors.toMiniMessage(prefix)));
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            resolvers.add(Placeholder.unparsed(placeholders[i], placeholders[i + 1]));
        }
        return MiniMessage.miniMessage().deserialize(Colors.toMiniMessage(raw), TagResolver.resolver(resolvers));
    }

    public void send(CommandSender sender, String key, String... placeholders) {
        sender.sendMessage(get(key, placeholders));
    }
}
