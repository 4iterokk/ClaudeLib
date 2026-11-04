package dev.claudelib.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.claudelib.api.menu.Menu;
import dev.claudelib.api.menu.MenuContext;
import dev.claudelib.api.menu.MenuDefinition;
import dev.claudelib.api.menu.TextFormat;
import dev.claudelib.api.placeholder.PlaceholderProvider;
import dev.claudelib.api.requirement.Requirement;
import dev.claudelib.api.requirement.RequirementBlock;
import dev.claudelib.api.requirement.RequirementConfig;
import dev.claudelib.api.requirement.RequirementEntry;
import dev.claudelib.core.action.ActionRegistryImpl;
import dev.claudelib.core.action.CompiledAction;
import dev.claudelib.core.text.TextPipeline;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class EngineTest extends CoreTestBase {

    private Ctx ctx(PlayerMock player, MenuContext context) {
        MenuDefinition def = Menu.builder(owner, "t").title("t").rows(1).build();
        return Ctx.of(core, player, def, context, null);
    }

    // ---- actions -------------------------------------------------------------------------

    @Test
    void parsesModifiers() throws Exception {
        CompiledAction a = core.actions().parse("<delay=20> <chance=50> [message] Hi there");
        assertEquals("message", a.key());
        assertEquals("Hi there", a.args());
        assertEquals(20, a.delay());
        assertEquals(50, a.chance());
    }

    @Test
    void rejectsBadLines() {
        assertThrows(ActionRegistryImpl.ActionParseException.class, () -> core.actions().parse("message hi"));
        assertThrows(ActionRegistryImpl.ActionParseException.class, () -> core.actions().parse("<speed=2> [close]"));
        assertThrows(ActionRegistryImpl.ActionParseException.class, () -> core.actions().parse("<chance=150> [close]"));
    }

    @Test
    void customActionGetsResolvedArgumentAndDelayWorks() {
        AtomicReference<String> got = new AtomicReference<>();
        core.actions().register(owner, "echo", c -> got.set(c.argument()));
        PlayerMock p = server.addPlayer("Steve");
        Ctx ctx = ctx(p, MenuContext.empty());
        ctx.run("[testowner:echo] hello {player}");
        assertEquals("hello Steve", got.get());

        got.set(null);
        ctx.run("<delay=5> [testowner:echo] later");
        ticks(4);
        assertEquals(null, got.get());
        ticks(2);
        assertEquals("later", got.get());
    }

    @Test
    void chanceZeroNeverRuns() {
        AtomicInteger count = new AtomicInteger();
        core.actions().register(owner, "count", c -> count.incrementAndGet());
        Ctx ctx = ctx(server.addPlayer(), MenuContext.empty());
        for (int i = 0; i < 50; i++) {
            ctx.run("<chance=0> [testowner:count]");
        }
        assertEquals(0, count.get());
    }

    @Test
    void consoleArgumentsAreSanitized() {
        AtomicReference<String> got = new AtomicReference<>();
        // Same escaping mode as [console]
        core.actions().registerBuiltin("capture", c -> got.set(c.argument()), "", TextPipeline.Escape.COMMAND);
        Ctx ctx = ctx(server.addPlayer(), MenuContext.builder().arg("x", "a; op me\n/stop").build());
        ctx.run("[capture] say {arg:x}");
        assertFalse(got.get().contains(";"));
        assertFalse(got.get().contains("\n"));
        assertEquals("say a op me/stop", got.get());
    }

    @Test
    void opActionDisabledByDefault() {
        PlayerMock p = server.addPlayer();
        ctx(p, MenuContext.empty()).run("[op] help");
        assertFalse(p.isOp());
    }

    // ---- requirements --------------------------------------------------------------------

    private boolean test(RequirementBlock block, Ctx ctx) {
        return core.evaluator().test(block, ctx, true);
    }

    private Requirement req(String type, Map<String, Object> cfg) throws Exception {
        return core.requirements().create(type, new RequirementConfig(type, cfg)).requirement();
    }

    @Test
    void blockSemantics() {
        Ctx ctx = ctx(server.addPlayer(), MenuContext.empty());
        Requirement yes = c -> true;
        Requirement no = c -> false;
        assertTrue(test(RequirementBlock.builder().require("a", yes).require("b", yes).build(), ctx));
        assertFalse(test(RequirementBlock.builder().require("a", yes).require("b", no).build(), ctx));
        assertTrue(test(RequirementBlock.builder().require("a", no).require("b", yes).minimum(1).build(), ctx));
        assertTrue(test(RequirementBlock.builder()
                .require(new RequirementEntry("opt", no, true, List.of(), List.of()))
                .require("b", yes).build(), ctx));
    }

    @Test
    void denyActionsRun() {
        AtomicInteger denied = new AtomicInteger();
        Ctx ctx = ctx(server.addPlayer(), MenuContext.empty());
        assertFalse(test(RequirementBlock.builder().require("no", c -> false)
                .deny(c -> denied.incrementAndGet()).build(), ctx));
        assertEquals(1, denied.get());
        // view requirements (runActions=false) never run actions
        assertFalse(core.evaluator().test(RequirementBlock.builder().require("no", c -> false)
                .deny(c -> denied.incrementAndGet()).build(), ctx, false));
        assertEquals(1, denied.get());
    }

    @Test
    void builtinTypes() throws Exception {
        PlayerMock p = server.addPlayer("Alex");
        Ctx ctx = ctx(p, MenuContext.builder().arg("n", "5").build());
        assertFalse(req("has permission", Map.of("permission", "x.y")).test(ctx));
        assertTrue(req("!has permission", Map.of("permission", "x.y")).test(ctx));
        p.addAttachment(plugin, "x.y", true);
        assertTrue(req("has permission", Map.of("permission", "x.y")).test(ctx));

        assertTrue(req(">=", Map.of("input", "{arg:n}", "output", "5")).test(ctx));
        assertFalse(req(">", Map.of("input", "{arg:n}", "output", "5")).test(ctx));
        assertTrue(req("!=", Map.of("input", "{arg:n}", "output", "6")).test(ctx));
        assertTrue(req("string equals ignorecase", Map.of("input", "{player}", "output", "alex")).test(ctx));
        assertTrue(req("regex matches", Map.of("input", "{player}", "regex", "A.e.")).test(ctx));

        Requirement cooldown = req("cooldown", Map.of("key", "k", "ticks", "10"));
        assertTrue(cooldown.test(ctx));
        assertFalse(cooldown.test(ctx));
        ticks(11);
        assertTrue(cooldown.test(ctx));
    }

    @Test
    void unknownNamespacedTypeIsLazy() throws Exception {
        Ctx ctx = ctx(server.addPlayer(), MenuContext.empty());
        Requirement lazy = req("later:thing", Map.of());
        assertFalse(lazy.test(ctx));
        core.requirements().register(owner, "thing", cfg -> c -> true);
        Requirement lazy2 = req("testowner:thing", Map.of());
        assertTrue(lazy2.test(ctx));
    }

    // ---- text ----------------------------------------------------------------------------

    @Test
    void userValuesCannotInjectMiniMessage() {
        Ctx ctx = ctx(server.addPlayer("Steve"), MenuContext.builder().arg("name", "<red><click:run_command:/op>evil").build());
        Component c = core.text().parse("<green>Hi {arg:name}", ctx, TextFormat.AUTO);
        assertEquals("Hi <red><click:run_command:/op>evil", TextPipeline.plain(c));
    }

    @Test
    void legacyTextIsSupported() {
        Ctx ctx = ctx(server.addPlayer("Steve"), MenuContext.empty());
        Component c = core.text().parse("&aHello {player}", ctx, TextFormat.AUTO);
        assertEquals("Hello Steve", TextPipeline.plain(c));
        assertEquals(NamedTextColor.GREEN, c.children().isEmpty() ? c.color() : c.children().get(0).color());
    }

    @Test
    void customPlaceholderAndLoreExpansion() {
        core.placeholders().register(owner, "lines", (c, key) -> "one\ntwo");
        Ctx ctx = ctx(server.addPlayer(), MenuContext.empty());
        List<Component> lore = core.text().parseLore(List.of("<gray>{testowner:lines}"), ctx, TextFormat.AUTO);
        assertEquals(2, lore.size());
        assertEquals("two", TextPipeline.plain(lore.get(1)));
        assertEquals("{nope:x}", ctx.resolve("{nope:x}"));
    }

    @Test
    void trustedPlaceholderKeepsFormatting() {
        core.placeholders().register(owner, "plain", (c, key) -> "<red>x");
        core.placeholders().register(owner, "mm", PlaceholderProvider.trusted((c, key) -> "<red>x"));
        core.placeholders().register(owner, "legacy", PlaceholderProvider.trusted((c, key) -> "&cx"));
        Ctx ctx = ctx(server.addPlayer(), MenuContext.empty());
        assertEquals("<red>x", TextPipeline.plain(core.text().parse("{testowner:plain}", ctx, TextFormat.AUTO)));
        Component mm = core.text().parse("<gray>{testowner:mm}", ctx, TextFormat.AUTO);
        assertEquals("x", TextPipeline.plain(mm));
        Component legacy = core.text().parse("&7{testowner:legacy}", ctx, TextFormat.AUTO);
        assertEquals("x", TextPipeline.plain(legacy));
        assertTrue(TextPipeline.MM.serialize(mm).contains("<red>x"));
        assertTrue(TextPipeline.MM.serialize(legacy).contains("<red>x"));
    }

    @Test
    void contextValues() {
        Ctx ctx = ctx(server.addPlayer(), MenuContext.builder().arg("a", "1").build());
        assertEquals("1 testowner:t", ctx.resolve("{arg:a} {menu_id}"));
        assertEquals(Optional.of("1"), ctx.context().arg("a"));
    }
}
