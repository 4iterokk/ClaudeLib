package dev.claudelib.core;

import dev.claudelib.api.ClaudeLibApi;
import dev.claudelib.api.item.ItemSourceRegistry;
import dev.claudelib.api.placeholder.PlaceholderRegistry;
import dev.claudelib.core.action.ActionRegistryImpl;
import dev.claudelib.core.action.BuiltinActions;
import dev.claudelib.core.action.Displays;
import dev.claudelib.core.command.CommandServiceImpl;
import dev.claudelib.core.config.CoreConfig;
import dev.claudelib.core.config.Messages;
import dev.claudelib.core.file.FileUpdaterImpl;
import dev.claudelib.core.hologram.HologramServiceImpl;
import dev.claudelib.core.hook.VaultHook;
import dev.claudelib.core.item.ItemRenderer;
import dev.claudelib.core.item.ItemSourceRegistryImpl;
import dev.claudelib.core.item.ItemBuildersImpl;
import dev.claudelib.core.item.ProfileCache;
import dev.claudelib.core.menu.AnimationEngine;
import dev.claudelib.core.menu.ClickGuard;
import dev.claudelib.core.menu.MenuServiceImpl;
import dev.claudelib.core.particle.ParticleServiceImpl;
import dev.claudelib.core.parse.MenuParser;
import dev.claudelib.core.requirement.BuiltinRequirements;
import dev.claudelib.core.requirement.RequirementEvaluator;
import dev.claudelib.core.requirement.RequirementRegistryImpl;
import dev.claudelib.core.text.ColorizerImpl;
import dev.claudelib.core.text.Colors;
import dev.claudelib.core.text.PapiBridge;
import dev.claudelib.core.text.PlaceholderRegistryImpl;
import dev.claudelib.core.text.TextPipeline;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/** Wires all services together; also the {@link ClaudeLibApi} implementation. */
public final class Core implements ClaudeLibApi {

    private final JavaPlugin plugin;
    private CoreConfig config;
    private Messages messages;
    private final PlaceholderRegistryImpl placeholders = new PlaceholderRegistryImpl();
    private final PapiBridge papi = new PapiBridge();
    private final TextPipeline text;
    private final ColorizerImpl colors;
    private final ActionRegistryImpl actions;
    private final RequirementRegistryImpl requirements;
    private final RequirementEvaluator evaluator;
    private final ItemSourceRegistryImpl sources = new ItemSourceRegistryImpl();
    private final ItemRenderer renderer;
    private final ItemBuildersImpl itemBuilders;
    private final MenuParser parser;
    private final MenuServiceImpl menus;
    private final ClickGuard guard = new ClickGuard();
    private final BuiltinRequirements.Cooldowns cooldowns = new BuiltinRequirements.Cooldowns();
    private final VaultHook vault = new VaultHook();
    private final Displays displays;
    private final AnimationEngine animations;
    private final HologramServiceImpl holograms;
    private final ParticleServiceImpl particles;
    private final FileUpdaterImpl files = FileUpdaterImpl.INSTANCE;
    private final CommandServiceImpl commands;

    public Core(JavaPlugin plugin, CoreConfig config, Messages messages) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.text = new TextPipeline(placeholders, papi);
        this.colors = new ColorizerImpl(text);
        this.actions = new ActionRegistryImpl(this);
        this.displays = new Displays(plugin);
        this.requirements = new RequirementRegistryImpl(this);
        this.evaluator = new RequirementEvaluator(this);
        ProfileCache profiles = new ProfileCache(plugin);
        this.renderer = new ItemRenderer(text, profiles);
        this.itemBuilders = new ItemBuildersImpl(colors, profiles);
        this.parser = new MenuParser(actions, requirements, sources);
        this.animations = new AnimationEngine(this);
        this.menus = new MenuServiceImpl(this);
        this.holograms = new HologramServiceImpl(this);
        this.particles = new ParticleServiceImpl(this);
        this.commands = new CommandServiceImpl(this);
        BuiltinActions.register(this);
        BuiltinRequirements.register(this);
    }

    /** Owning plugin disabled: drop everything it registered. */
    public void unload(Plugin owner) {
        menus.unloadPlugin(owner);
        actions.unload(owner);
        requirements.raw().removeAll(owner);
        placeholders.raw().removeAll(owner);
        sources.raw().removeAll(owner);
        holograms.removeAll(owner);
        particles.unload(owner);
        commands.unregisterAll(owner);
    }

    public void reloadConfig(CoreConfig config, Messages messages) {
        this.config = config;
        this.messages = messages;
        Colors.clearCaches();
    }

    public JavaPlugin plugin() {
        return plugin;
    }

    public CoreConfig config() {
        return config;
    }

    public Messages messages() {
        return messages;
    }

    public TextPipeline text() {
        return text;
    }

    public RequirementEvaluator evaluator() {
        return evaluator;
    }

    public ItemSourceRegistryImpl sources() {
        return sources;
    }

    public ItemRenderer renderer() {
        return renderer;
    }

    public MenuParser parser() {
        return parser;
    }

    public ClickGuard guard() {
        return guard;
    }

    public BuiltinRequirements.Cooldowns cooldowns() {
        return cooldowns;
    }

    public Displays displays() {
        return displays;
    }

    public AnimationEngine animations() {
        return animations;
    }

    public VaultHook vault() {
        return vault;
    }

    public PapiBridge papi() {
        return papi;
    }

    public PlaceholderRegistryImpl placeholderRegistry() {
        return placeholders;
    }

    // ---- ClaudeLibApi ----------------------------------------------------------------------

    @Override
    public MenuServiceImpl menus() {
        return menus;
    }

    @Override
    public ActionRegistryImpl actions() {
        return actions;
    }

    @Override
    public RequirementRegistryImpl requirements() {
        return requirements;
    }

    @Override
    public PlaceholderRegistry placeholders() {
        return placeholders;
    }

    @Override
    public ItemSourceRegistry items() {
        return sources;
    }

    @Override
    public ColorizerImpl colors() {
        return colors;
    }

    @Override
    public HologramServiceImpl holograms() {
        return holograms;
    }

    @Override
    public ParticleServiceImpl particles() {
        return particles;
    }

    @Override
    public FileUpdaterImpl files() {
        return files;
    }

    @Override
    public ItemBuildersImpl itemBuilders() {
        return itemBuilders;
    }

    @Override
    public CommandServiceImpl commands() {
        return commands;
    }
}
