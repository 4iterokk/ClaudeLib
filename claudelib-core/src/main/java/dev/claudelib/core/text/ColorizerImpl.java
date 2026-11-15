package dev.claudelib.core.text;

import dev.claudelib.api.menu.TextFormat;
import dev.claudelib.api.text.Colorizer;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;

/** {@link Colorizer} backed by {@link Colors} and the {@link TextPipeline}. */
public final class ColorizerImpl implements Colorizer {

    private final TextPipeline pipeline;

    public ColorizerImpl(TextPipeline pipeline) {
        this.pipeline = pipeline;
    }

    @Override
    public Component colorize(String text) {
        return colorize(text, TextFormat.AUTO);
    }

    @Override
    public Component colorize(String text, TextFormat format) {
        if (text == null || text.isEmpty()) {
            return Component.empty();
        }
        return Colors.parseMiniMessage(TextPipeline.toSource(text, format == null ? TextFormat.AUTO : format));
    }

    @Override
    public Component colorize(Player player, String text) {
        if (text == null || text.isEmpty()) {
            return Component.empty();
        }
        String source = TextPipeline.toSource(text, TextFormat.AUTO);
        if (player != null) {
            source = pipeline.resolvePapi(source, player, TextPipeline.Escape.MINIMESSAGE);
        }
        return Colors.parseMiniMessage(source);
    }

    @Override
    public List<Component> colorize(List<String> lines) {
        List<Component> out = new ArrayList<>(lines.size());
        for (String line : lines) {
            out.add(colorize(line));
        }
        return out;
    }

    @Override
    public Component colorizeItem(String text) {
        return colorize(text).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    @Override
    public List<Component> colorizeLore(List<String> lines) {
        List<Component> out = new ArrayList<>(lines.size());
        for (String line : lines) {
            if (line == null) {
                continue;
            }
            for (String part : line.split("\n", -1)) {
                out.add(colorizeItem(part));
            }
        }
        return out;
    }

    @Override
    public String toMiniMessage(String text) {
        return Colors.toMiniMessage(text);
    }

    @Override
    public String legacy(String text) {
        return legacy(colorize(text));
    }

    @Override
    public String legacy(Component component) {
        return component == null ? "" : Colors.SECTION.serialize(component);
    }

    @Override
    public String strip(String text) {
        return Colors.strip(text);
    }
}
