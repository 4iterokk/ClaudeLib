package dev.claudelib.core.action;

import dev.claudelib.api.action.ActionRegistry;
import dev.claudelib.api.action.ClickAction;
import dev.claudelib.api.action.ScriptAction;
import dev.claudelib.core.Core;
import dev.claudelib.core.Ctx;
import dev.claudelib.core.registry.OwnedRegistry;
import dev.claudelib.core.text.TextPipeline;
import dev.claudelib.core.util.Keys;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.plugin.Plugin;

/** Action registry + action line parser + executor. */
public final class ActionRegistryImpl implements ActionRegistry {

    /**
     * Registered action type.
     *
     * @param handler handler
     * @param escape  how the argument is resolved; {@code null} = passed unresolved (handler parses text itself)
     */
    public record Def(ClickAction handler, TextPipeline.Escape escape) {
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

    private static final Pattern LINE = Pattern.compile("^\\s*((?:<[a-z_]+=[^>]*>\\s*)*)\\[([^\\]]+)]\\s?(.*)$",
            Pattern.DOTALL);
    private static final Pattern MODIFIER = Pattern.compile("<([a-z_]+)=([^>]*)>");

    private final Core core;
    private final OwnedRegistry<Def> registry = new OwnedRegistry<>();
    private final Map<String, CompiledAction> cache = new ConcurrentHashMap<>();
    private final Set<String> warned = ConcurrentHashMap.newKeySet();

    public ActionRegistryImpl(Core core) {
        this.core = core;
    }

    // ---- registration ----------------------------------------------------------------------

    @Override
    public void register(Plugin owner, String key, ClickAction action, String usage) {
        registry.put(Keys.namespaced(owner, Keys.requireSimple(key)), owner, new Def(action, TextPipeline.Escape.NONE),
                usage);
    }

    /** Built-in action without namespace. */
    public void registerBuiltin(String key, java.util.function.Consumer<Ctx> action, String usage,
                                TextPipeline.Escape escape) {
        ClickAction handler = c -> action.accept((Ctx) c);
        registry.put(key, core.plugin(), new Def(handler, escape), usage);
    }

    @Override
    public boolean unregister(Plugin owner, String key) {
        return registry.remove(Keys.namespaced(owner, key), owner);
    }

    @Override
    public Set<String> keys() {
        return registry.keys();
    }

    public OwnedRegistry<Def> raw() {
        return registry;
    }

    public Optional<Def> find(String key) {
        return registry.get(key).map(OwnedRegistry.Entry::value);
    }

    // ---- parsing ---------------------------------------------------------------------------

    /**
     * Parses an action line. Unknown built-in keys are errors; unknown namespaced keys are accepted
     * (the owning plugin may enable later) and reported via {@link CompiledAction#isKnown()}.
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
                    case "delay" -> delay = Integer.parseInt(value);
                    case "chance" -> chance = (int) Math.round(Double.parseDouble(value));
                    default -> throw new ActionParseException("Unknown action modifier <" + name + "=...>",
                            Keys.didYouMean(name, List.of("delay", "chance")).orElse("use <delay=ticks> or <chance=0-100>"));
                }
            } catch (NumberFormatException e) {
                throw new ActionParseException("Modifier <" + name + "=" + value + "> needs a number", null);
            }
        }
        if (delay < 0) {
            throw new ActionParseException("delay must be >= 0", null);
        }
        if (chance < 0 || chance > 100) {
            throw new ActionParseException("chance must be 0..100", null);
        }
        String key = m.group(2).trim().toLowerCase(Locale.ROOT);
        String args = m.group(3).trim();
        boolean known = registry.get(key).isPresent();
        if (!known && key.indexOf(':') < 0) {
            throw new ActionParseException("Unknown action [" + key + "]",
                    Keys.didYouMean(key, keys()).orElse("see /claudelib dump-registry for all actions"));
        }
        CompiledAction compiled = new CompiledAction(this, line, key, args, delay, chance);
        cache.put(line, compiled);
        return compiled;
    }

    /** Clears the parse cache (on reload, after registrations change). */
    public void clearCache() {
        cache.clear();
    }

    // ---- execution -------------------------------------------------------------------------

    public void runLine(String line, Ctx ctx) {
        try {
            parse(line).execute(ctx);
        } catch (ActionParseException e) {
            warnOnce("parse:" + line, "Bad action in " + ctx.menu().id() + ": " + e.getMessage()
                    + e.hint().map(h -> " (" + h + ")").orElse(""));
        }
    }

    public void runAll(List<ClickAction> actions, Ctx ctx) {
        for (ClickAction action : actions) {
            run(action, ctx);
        }
    }

    public void run(ClickAction action, Ctx ctx) {
        try {
            if (action instanceof ScriptAction script) {
                runLine(script.line(), ctx);
            } else {
                action.execute(ctx);
            }
        } catch (RuntimeException e) {
            core.plugin().getLogger().log(java.util.logging.Level.WARNING,
                    "Action failed in menu " + ctx.menu().id() + " for " + ctx.player().getName(), e);
        }
    }

    void execute(CompiledAction action, Ctx ctx) {
        Optional<Def> def = find(action.key());
        if (def.isEmpty()) {
            warnOnce("missing:" + action.key(), "Action [" + action.key() + "] is not registered (menu "
                    + ctx.menu().id() + ")" + Keys.didYouMean(action.key(), keys()).map(h -> ", " + h).orElse(""));
            return;
        }
        TextPipeline.Escape escape = def.get().escape();
        String argument = escape == null ? action.args() : core.text().resolve(action.args(), ctx, escape);
        def.get().handler().execute(ctx.withArgument(argument));
    }

    Core core() {
        return core;
    }

    private void warnOnce(String key, String message) {
        if (warned.add(key)) {
            core.plugin().getLogger().warning(message);
        }
    }
}
