package dev.claudelib.core;

import dev.claudelib.api.action.ActionArgs;
import dev.claudelib.api.action.ActionContext;
import dev.claudelib.api.item.PageEntry;
import dev.claudelib.api.menu.ClickKind;
import dev.claudelib.api.menu.MenuContext;
import dev.claudelib.api.menu.MenuDefinition;
import dev.claudelib.api.menu.MenuSession;
import dev.claudelib.api.menu.TextFormat;
import dev.claudelib.api.placeholder.PlaceholderContext;
import dev.claudelib.api.requirement.RequirementContext;
import dev.claudelib.core.menu.MenuSessionImpl;
import dev.claudelib.core.text.TextPipeline;
import java.util.Optional;
import java.util.OptionalInt;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/** The single implementation of every API context interface. Immutable; {@code with*} returns copies. */
public final class Ctx implements ActionContext, RequirementContext, PlaceholderContext {

    private final Core core;
    private final Player player;
    private final MenuDefinition menu;
    private final MenuContext context;
    private final MenuSessionImpl session;
    private final PageEntry entry;
    private final ClickKind kind;
    private final int slot;
    private final String argument;
    private final ActionArgs args;
    private final ActionArgs rawArgs;

    private Ctx(Core core, Player player, MenuDefinition menu, MenuContext context, MenuSessionImpl session,
                PageEntry entry, ClickKind kind, int slot, String argument, ActionArgs args,
                ActionArgs rawArgs) {
        this.core = core;
        this.player = player;
        this.menu = menu;
        this.context = context;
        this.session = session;
        this.entry = entry;
        this.kind = kind;
        this.slot = slot;
        this.argument = argument;
        this.args = args;
        this.rawArgs = rawArgs;
    }

    public static Ctx of(Core core, Player player, MenuDefinition menu, MenuContext context, MenuSessionImpl session) {
        return new Ctx(core, player, menu, context, session, null, null, -1, "", null, null);
    }

    public static Ctx of(Core core, MenuSessionImpl session) {
        return of(core, session.player(), session.menu(), session.context(), session);
    }

    public Ctx withEntry(PageEntry entry) {
        return new Ctx(core, player, menu, context, session, entry, kind, slot, argument, args, rawArgs);
    }

    public Ctx withClick(ClickKind kind, int slot) {
        return new Ctx(core, player, menu, context, session, entry, kind, slot, argument, args, rawArgs);
    }

    public Ctx withArgument(String argument) {
        return new Ctx(core, player, menu, context, session, entry, kind, slot, argument, null, null);
    }

    /**
     * @param args    parsed arguments, {@code null} = parse {@code argument} leniently on demand
     * @param rawArgs the same arguments with unresolved placeholders
     */
    public Ctx withArguments(String argument, ActionArgs args, ActionArgs rawArgs) {
        return new Ctx(core, player, menu, context, session, entry, kind, slot, argument, args, rawArgs);
    }

    public Ctx withSession(MenuSessionImpl session) {
        return new Ctx(core, player, menu, context, session, entry, kind, slot, argument, args, rawArgs);
    }

    public Core core() {
        return core;
    }

    public Optional<MenuSessionImpl> sessionImpl() {
        return Optional.ofNullable(session);
    }

    /** Effective text format: the menu's, else the config default. */
    public TextFormat format() {
        return menu.textFormat().orElse(core.config().defaultTextFormat());
    }

    @Override
    public Player player() {
        return player;
    }

    @Override
    public MenuDefinition menu() {
        return menu;
    }

    @Override
    public MenuContext context() {
        return context;
    }

    @Override
    public Optional<MenuSession> findSession() {
        return Optional.ofNullable(session);
    }

    @Override
    public Optional<PageEntry> entry() {
        return Optional.ofNullable(entry);
    }

    @Override
    public String resolve(String text) {
        return core.text().resolve(text, this, TextPipeline.Escape.NONE);
    }

    @Override
    public String argument() {
        return argument;
    }

    @Override
    public ActionArgs args() {
        return args != null ? args : ActionArgs.parse(argument);
    }

    /**
     * A flag as written in the action line. Flags shown as text must be formatted from this: passing a resolved
     * value to {@link #text} would parse player input as a template.
     */
    public Optional<String> rawFlag(String name) {
        return rawArgs == null ? Optional.empty() : rawArgs.flag(name);
    }

    @Override
    public Component text(String template) {
        return core.text().parse(template, this, format());
    }

    @Override
    public Optional<ClickKind> clickKind() {
        return Optional.ofNullable(kind);
    }

    @Override
    public OptionalInt slot() {
        return slot < 0 ? OptionalInt.empty() : OptionalInt.of(slot);
    }

    @Override
    public void run(String line) {
        core.actions().runLine(line, this);
    }
}
