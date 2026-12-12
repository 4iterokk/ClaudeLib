package dev.claudelib.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.claudelib.api.action.ActionFlag;
import dev.claudelib.api.action.ActionType;
import dev.claudelib.api.command.Argument;
import dev.claudelib.api.command.ArgumentType;
import dev.claudelib.api.command.ClaudeCommand;
import dev.claudelib.api.command.Flag;
import dev.claudelib.api.hologram.Hologram;
import dev.claudelib.api.hologram.HologramType;
import dev.claudelib.api.particle.ParticleBackend;
import dev.claudelib.core.action.ActionRegistryImpl;
import dev.claudelib.core.parse.MenuParser;
import dev.claudelib.core.registry.OwnedRegistry;
import dev.claudelib.core.text.TextPipeline;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Comparator;

/** Writes {@code registry.json}: everything a menu author (or agent) can reference. */
public final class RegistryDumper {

    private RegistryDumper() {
    }

    public static JsonObject dump(Core core) {
        JsonObject root = new JsonObject();
        root.addProperty("claudelib_version", core.plugin().getPluginMeta().getVersion());
        root.add("actions", actions(core));
        root.add("requirements", entries(core.requirements().raw().entries()));
        JsonArray placeholders = new JsonArray();
        for (String b : TextPipeline.BUILTINS) {
            JsonObject o = new JsonObject();
            o.addProperty("key", "{" + b + "}");
            o.addProperty("owner", core.plugin().getName());
            placeholders.add(o);
        }
        for (OwnedRegistry.Entry<?> e : sorted(core.placeholderRegistry().raw().entries())) {
            JsonObject o = new JsonObject();
            o.addProperty("key", "{" + e.key() + "}");
            o.addProperty("owner", e.owner().getName());
            placeholders.add(o);
        }
        root.add("placeholders", placeholders);
        root.add("item_sources", entries(core.sources().raw().entries()));
        JsonArray menus = new JsonArray();
        core.menus().menus().stream().sorted(Comparator.comparing(m -> m.id().toString())).forEach(m -> {
            JsonObject o = new JsonObject();
            o.addProperty("id", m.id().toString());
            o.addProperty("owner", m.owner().getName());
            o.addProperty("source", m.source().map(Path::toString).orElse("java"));
            JsonArray cmds = new JsonArray();
            m.openCommands().forEach(cmds::add);
            o.add("open_commands", cmds);
            o.addProperty("items", m.items().size());
            menus.add(o);
        });
        root.add("menus", menus);
        JsonArray commands = new JsonArray();
        core.commands().all().stream()
                .sorted(Comparator.comparing((ClaudeCommand c) -> c.owner().getName()).thenComparing(ClaudeCommand::name))
                .forEach(c -> commands.add(command(c, "/" + c.name())));
        root.add("commands", commands);
        JsonArray holograms = new JsonArray();
        core.holograms().all().stream()
                .sorted(Comparator.comparing((Hologram h) -> h.owner().getName())
                        .thenComparing(Hologram::id))
                .forEach(h -> {
                    JsonObject o = new JsonObject();
                    o.addProperty("id", h.id());
                    o.addProperty("owner", h.owner().getName());
                    o.addProperty("type", h.type().name());
                    o.addProperty("lines", h.lines().size());
                    holograms.add(o);
                });
        root.add("holograms", holograms);
        JsonArray hologramTypes = new JsonArray();
        for (HologramType t : HologramType.values()) {
            JsonObject o = new JsonObject();
            o.addProperty("type", t.name());
            o.addProperty("available", core.holograms().isAvailable(t));
            hologramTypes.add(o);
        }
        root.add("hologram_types", hologramTypes);
        JsonArray particleAnimations = new JsonArray();
        core.particles().raw().entries().stream()
                .sorted(Comparator.comparing(OwnedRegistry.Entry::key))
                .forEach(e -> {
                    JsonObject o = new JsonObject();
                    o.addProperty("key", e.key());
                    o.addProperty("owner", e.owner().getName());
                    o.addProperty("duration_ticks", e.value().duration());
                    o.addProperty("loop", e.value().loop());
                    o.addProperty("backend", e.value().backend().name());
                    particleAnimations.add(o);
                });
        root.add("particle_animations", particleAnimations);
        JsonArray particleBackends = new JsonArray();
        for (ParticleBackend b : ParticleBackend.values()) {
            JsonObject o = new JsonObject();
            o.addProperty("backend", b.name());
            o.addProperty("available", core.particles().isAvailable(b));
            particleBackends.add(o);
        }
        root.add("particle_backends", particleBackends);
        JsonObject keys = new JsonObject();
        JsonArray menuKeys = new JsonArray();
        MenuParser.MENU_KEYS.forEach(menuKeys::add);
        JsonArray itemKeys = new JsonArray();
        MenuParser.ITEM_KEYS.forEach(itemKeys::add);
        keys.add("menu", menuKeys);
        keys.add("item", itemKeys);
        root.add("yaml_keys", keys);
        return root;
    }

    public static Path write(Core core) throws IOException {
        Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
        Path out = core.plugin().getDataFolder().toPath().resolve("registry.json");
        Files.createDirectories(out.getParent());
        Files.writeString(out, gson.toJson(dump(core)), StandardCharsets.UTF_8);
        return out;
    }

    private static JsonObject command(ClaudeCommand c, String path) {
        JsonObject o = new JsonObject();
        o.addProperty("name", c.name());
        o.addProperty("owner", c.owner().getName());
        String args = c.argumentUsage();
        o.addProperty("usage", c.handler().isPresent() ? (args.isEmpty() ? path : path + " " + args) : path + " ...");
        o.addProperty("description", c.description());
        o.addProperty("permission", c.permission().orElse(""));
        o.addProperty("senders", c.senders().name().toLowerCase(java.util.Locale.ROOT));
        JsonArray aliases = new JsonArray();
        c.aliases().forEach(aliases::add);
        o.add("aliases", aliases);
        JsonArray arguments = new JsonArray();
        for (Argument<?> a : c.arguments()) {
            JsonObject ao = new JsonObject();
            ao.addProperty("name", a.name());
            ao.addProperty("type", a.type().name());
            ao.addProperty("optional", a.isOptional());
            arguments.add(ao);
        }
        o.add("arguments", arguments);
        JsonArray flags = new JsonArray();
        for (Flag<?> f : c.flags()) {
            JsonObject fo = new JsonObject();
            fo.addProperty("name", f.name());
            fo.addProperty("type", f.type().map(ArgumentType::name).orElse("switch"));
            JsonArray fa = new JsonArray();
            f.aliases().forEach(fa::add);
            fo.add("aliases", fa);
            fo.addProperty("permission", f.permission().orElse(""));
            fo.addProperty("description", f.description());
            flags.add(fo);
        }
        o.add("flags", flags);
        if (c.cooldownTicks() > 0) {
            o.addProperty("cooldown_ticks", c.cooldownTicks());
        }
        JsonArray subs = new JsonArray();
        c.subcommands().forEach(s -> subs.add(command(s, path + " " + s.name())));
        o.add("subcommands", subs);
        return o;
    }

    private static JsonArray actions(Core core) {
        JsonArray arr = new JsonArray();
        for (OwnedRegistry.Entry<ActionRegistryImpl.Def> e : sorted(core.actions().raw().entries())) {
            ActionType type = e.value().type();
            JsonObject o = new JsonObject();
            o.addProperty("key", e.key());
            o.addProperty("owner", e.owner().getName());
            o.addProperty("usage", e.usage());
            o.addProperty("description", type.description());
            o.addProperty("argument", type.argumentMode().name().toLowerCase(java.util.Locale.ROOT));
            JsonArray flags = new JsonArray();
            for (ActionFlag f : type.flags()) {
                JsonObject fo = new JsonObject();
                fo.addProperty("name", f.name());
                fo.addProperty("type", f.type().name().toLowerCase(java.util.Locale.ROOT));
                JsonArray aliases = new JsonArray();
                f.aliases().forEach(aliases::add);
                fo.add("aliases", aliases);
                fo.addProperty("description", f.description());
                flags.add(fo);
            }
            o.add("flags", flags);
            arr.add(o);
        }
        return arr;
    }

    private static <T> JsonArray entries(Collection<OwnedRegistry.Entry<T>> entries) {
        JsonArray arr = new JsonArray();
        for (OwnedRegistry.Entry<?> e : sorted(entries)) {
            JsonObject o = new JsonObject();
            o.addProperty("key", e.key());
            o.addProperty("owner", e.owner().getName());
            o.addProperty("usage", e.usage());
            arr.add(o);
        }
        return arr;
    }

    private static <T> java.util.List<OwnedRegistry.Entry<T>> sorted(Collection<OwnedRegistry.Entry<T>> entries) {
        return entries.stream().sorted(Comparator.comparing(OwnedRegistry.Entry::key)).toList();
    }
}
