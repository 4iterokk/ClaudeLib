package dev.claudelib.core.action;

import dev.claudelib.api.action.ActionArgs;
import dev.claudelib.api.action.ActionFlag;
import dev.claudelib.api.action.ActionRegistry;
import dev.claudelib.api.action.ActionScript;
import dev.claudelib.api.action.ActionType;
import dev.claudelib.api.action.ClickAction;
import dev.claudelib.api.action.ScriptAction;
import dev.claudelib.api.menu.Menu;
import dev.claudelib.api.menu.MenuContext;
import dev.claudelib.api.menu.MenuDefinition;
import dev.claudelib.core.Core;
import dev.claudelib.core.Ctx;
import dev.claudelib.core.registry.OwnedRegistry;
import dev.claudelib.core.text.TextPipeline;
import dev.claudelib.core.text.UnsafeValueException;
import dev.claudelib.core.util.Keys;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Action registry + action line parser + executor + standalone scripts. */
public final class ActionRegistryImpl implements ActionRegistry {

    /**
     * Registered action type.
     *
     * @param type   type
     * @param escape how the positional text is resolved; {@code null} = passed unresolved (handler parses text itself)
     */
    public record Def(ActionType type, TextPipeline.Escape escape) {

        public ClickAction handler() {
            return type.handler();
        }
    }

    /** Thrown for malformed action lines. */
    public static final class ActionParseException extends Exception {
        private static final long serialVersionUID = 1L;
        private final String hint;

        public ActionParseException(String message, String hint) {
            super(message);
            this.hint = hint;
        }

        public Optional<String> hint() {
            return Optional.ofNullable(hint);
        }
    }

    /** Id of the virtual menu used as {@code ctx.menu()} for standalone scripts. */
    public static final String STANDALONE_MENU_ID = "_actions";

    private static final Pattern LINE = Pattern.compile("^\\s*((?:<[a-z_]+=[^>]*>\\s*)*)\\[([^\\]]+)]\\s?(.*)$",
            Pattern.DOTALL);
    private static final Pattern MODIFIER = Pattern.compile("<([a-z_]+)=([^>]*)>");

    private final Core core;
    private final OwnedRegistry<Def> registry = new OwnedRegistry<>();
    private final Map<String, CompiledAction> cache = new ConcurrentHashMap<>();
    private final Map<String, MenuDefinition> standaloneMenus = new ConcurrentHashMap<>();
    private final Set<String> warned = ConcurrentHashMap.newKeySet();

    public ActionRegistryImpl(Core core) {
        this.core = core;
    }

    // ---- registration ----------------------------------------------------------------------

    @Override
    public void register(Plugin owner, ActionType type) {
        String key = Keys.namespaced(owner, Keys.requireSimple(type.key()));
        registry.put(key, owner, new Def(type, escapeOf(type.argumentMode())), type.usage());
        clearCache();
    }

    /** Built-in action without namespace. */
    public void registerBuiltin(ActionType type) {
        registry.put(Keys.requireSimple(type.key()), core.plugin(), new Def(type, escapeOf(type.argumentMode())),
                type.usage());
    }

    /** Built-in action without namespace and flags. */
    public void registerBuiltin(String key, java.util.function.Consumer<Ctx> action, String usage,
                                TextPipeline.Escape escape) {
        ClickAction handler = c -> action.accept((Ctx) c);
        ActionType type = ActionType.builder(key).usage(usage).argument(modeOf(escape)).handler(handler).build();
        registry.put(key, core.plugin(), new Def(type, escape), usage);
    }

    private static TextPipeline.Escape escapeOf(ActionType.ArgumentMode mode) {
        return switch (mode) {
            case COMMAND -> TextPipeline.Escape.COMMAND;
            case PLAIN -> TextPipeline.Escape.NONE;
            case TEMPLATE -> null;
        };
    }

    private static ActionType.ArgumentMode modeOf(TextPipeline.Escape escape) {
        if (escape == null) {
            return ActionType.ArgumentMode.TEMPLATE;
        }
        return switch (escape) {
            case COMMAND, COMMAND_LINE -> ActionType.ArgumentMode.COMMAND;
            case NONE, MINIMESSAGE -> ActionType.ArgumentMode.PLAIN;
        };
    }

    @Override
    public boolean unregister(Plugin owner, String key) {
        boolean removed = registry.remove(Keys.namespaced(owner, key), owner);
        if (removed) {
            clearCache();
        }
        return removed;
    }

    @Override
    public Set<String> keys() {
        return registry.keys();
    }

    @Override
    public Optional<ActionType> type(String key) {
        return find(key.toLowerCase(Locale.ROOT)).map(Def::type);
    }

    public OwnedRegistry<Def> raw() {
        return registry;
    }

    public Optional<Def> find(String key) {
        return registry.get(key).map(OwnedRegistry.Entry::value);
    }

    /** Owning plugin disabled. */
    public void unload(Plugin owner) {
        registry.removeAll(owner);
        standaloneMenus.remove(owner.getName());
        clearCache();
    }

    // ---- parsing ---------------------------------------------------------------------------

    /**
     * Parses an action line. Unknown built-in keys are errors; unknown namespaced keys are accepted
     * (the owning plugin may enable later) and reported via {@link CompiledAction#isKnown()}.
     * Flag values of known types are type-checked; unknown flags become {@link CompiledAction#warnings()}.
     */
    public CompiledAction parse(String line) throws ActionParseException {
        CompiledAction cached = cache.get(line);
        if (cached != null) {
            return cached;
        }
        Matcher m = LINE.matcher(line);
        if (!m.matches()) {
            throw new ActionParseException("Invalid action '" + line + "'",
                    "expected \"[type] arguments\", e.g. \"[message] Hello\"");
        }
        int delay = 0;
        int chance = 100;
        Matcher mod = MODIFIER.matcher(m.group(1));
        while (mod.find()) {
            String name = mod.group(1);
            String value = mod.group(2).trim();
            try {
                switch (name) {
                    case "delay" -> delay = ActionArgs.parseTicks(value)
                            .orElseThrow(() -> new NumberFormatException(value));
                    case "chance" -> chance = (int) Math.round(Double.parseDouble(value));
                    default -> throw new ActionParseException("Unknown action modifier <" + name + "=...>",
                            Keys.didYouMean(name, List.of("delay", "chance")).orElse("use <delay=ticks> or <chance=0-100>"));
                }
            } catch (NumberFormatException e) {
                throw new ActionParseException("Modifier <" + name + "=" + value + "> needs a number",
                        name.equals("delay") ? "ticks or a duration: <delay=20>, <delay=2s>" : null);
            }
        }
        if (chance < 0 || chance > 100) {
            throw new ActionParseException("chance must be 0..100", null);
        }
        String key = m.group(2).trim().toLowerCase(Locale.ROOT);
        String args = m.group(3).trim();
        Optional<Def> def = find(key);
        if (def.isEmpty() && key.indexOf(':') < 0) {
            throw new ActionParseException("Unknown action [" + key + "]",
                    Keys.didYouMean(key, keys()).orElse("see /claudelib dump-registry for all actions"));
        }
        List<String> warnings = def.isPresent() ? validateFlags(def.get().type(), args) : List.of();
        CompiledAction compiled = new CompiledAction(this, line, key, args, delay, chance, warnings);
        cache.put(line, compiled);
        return compiled;
    }

    private static List<String> validateFlags(ActionType type, String rawArgs) throws ActionParseException {
        if (type.flags().isEmpty()) {
            return List.of();
        }
        ActionArgs split = type.split(rawArgs);
        for (Map.Entry<String, String> e : split.flags().entrySet()) {
            String value = e.getValue();
            if (value.indexOf('{') >= 0 || value.indexOf('%') >= 0) {
                continue; // resolved at run time
            }
            ActionFlag flag = type.flag(e.getKey()).orElseThrow();
            Optional<String> problem = flag.validate(value);
            if (problem.isPresent()) {
                throw new ActionParseException("Flag -" + flag.name() + " of [" + type.key() + "] "
                        + problem.get() + ", got '" + value + "'", "usage: " + type.usage());
            }
        }
        List<String> warnings = new ArrayList<>();
        List<String> names = new ArrayList<>();
        type.flags().forEach(f -> {
            names.add(f.name());
            names.addAll(f.aliases());
        });
        for (String token : split.ignoredFlags()) {
            String name = token.replaceFirst("^--?", "").replaceFirst("[:=].*$", "").toLowerCase(Locale.ROOT);
            warnings.add("Unknown flag " + token + " for [" + type.key() + "], kept as text"
                    + Keys.didYouMean(name, names).map(h -> " (" + h + ")").orElse(" (write \\" + token
                    + " to silence this)"));
        }
        return warnings;
    }

    /** Clears the parse cache (on reload, after registrations change). */
    public void clearCache() {
        cache.clear();
    }

    // ---- standalone ------------------------------------------------------------------------

    @Override
    public ActionScript compile(Plugin owner, List<String> lines) {
        return ActionScriptImpl.compile(this, owner, lines);
    }

    @Override
    public void run(Plugin owner, Player player, MenuContext context, List<String> lines) {
        ActionScriptImpl script = ActionScriptImpl.compile(this, owner, lines);
        script.errors().forEach(e -> warnOnce(owner.getName() + ":" + e, owner, e.toString()));
        script.run(player, context);
    }

    /** Virtual empty menu used as {@code ctx.menu()} outside menus. */
    MenuDefinition standaloneMenu(Plugin owner) {
        return standaloneMenus.computeIfAbsent(owner.getName(), n -> Menu.builder(owner, STANDALONE_MENU_ID)
                .title(owner.getName()).rows(1).build());
    }

    // ---- execution -------------------------------------------------------------------------

    public void runLine(String line, Ctx ctx) {
        try {
            parse(line).execute(ctx);
        } catch (ActionParseException e) {
            warnOnce("parse:" + line, core.plugin(), "Bad action in " + ctx.menu().id() + ": " + e.getMessage()
                    + e.hint().map(h -> " (" + h + ")").orElse(""));
        }
    }

    /**
     * Runs actions in order; an aborting one (failed payment, unsafe command) stops the rest.
     *
     * @return false if the list was aborted
     */
    public boolean runAll(List<? extends ClickAction> actions, Ctx ctx) {
        for (ClickAction action : actions) {
            if (!run(action, ctx)) {
                return false;
            }
        }
        return true;
    }

    /** @return false if the action aborted its list (ordinary failures are logged and do not) */
    public boolean run(ClickAction action, Ctx ctx) {
        try {
            if (action instanceof ScriptAction script) {
                runLine(script.line(), ctx);
            } else {
                action.execute(ctx);
            }
        } catch (ActionAbortException e) {
            aborted(action.toString(), ctx, e);
            return false;
        } catch (RuntimeException e) {
            core.plugin().getLogger().log(java.util.logging.Level.WARNING,
                    "Action failed in menu " + ctx.menu().id() + " for " + ctx.player().getName(), e);
        }
        return true;
    }

    void aborted(String line, Ctx ctx, ActionAbortException e) {
        core.plugin().getLogger().fine(() -> line + " stopped its action list in menu " + ctx.menu().id() + " for "
                + ctx.player().getName() + ": " + e.getMessage());
    }

    void execute(CompiledAction action, Ctx ctx) {
        Optional<Def> found = find(action.key());
        if (found.isEmpty()) {
            warnOnce("missing:" + action.key(), core.plugin(), "Action [" + action.key() + "] is not registered (menu "
                    + ctx.menu().id() + ")" + Keys.didYouMean(action.key(), keys()).map(h -> ", " + h).orElse(""));
            return;
        }
        Def def = found.get();
        ActionArgs raw = action.split(def.type());
        TextPipeline.Escape escape = def.escape();
        String text;
        try {
            text = escape == null ? raw.text() : core.text().resolve(raw.text(), ctx, escape);
        } catch (UnsafeValueException e) {
            warnOnce("unsafe:" + action.line(), core.plugin(), "Not running '" + action.line() + "' (menu "
                    + ctx.menu().id() + "): " + e.getMessage()
                    + ". Write {name...} if the command really takes free text there.");
            throw new ActionAbortException(e.getMessage());
        }
        ActionArgs args = null;
        if (!def.type().flags().isEmpty()) {
            Map<String, String> flags = new LinkedHashMap<>();
            raw.flags().forEach((k, v) -> flags.put(k, core.text().resolve(v, ctx, TextPipeline.Escape.COMMAND)));
            args = ActionArgs.of(text, flags);
        }
        def.handler().execute(ctx.withArguments(text, args, raw));
    }

    Core core() {
        return core;
    }

    /** Logs a warning only the first time for a key. */
    public void warnOnce(String key, Plugin logTo, String message) {
        if (warned.add(key)) {
            logTo.getLogger().warning(message);
        }
    }
}
