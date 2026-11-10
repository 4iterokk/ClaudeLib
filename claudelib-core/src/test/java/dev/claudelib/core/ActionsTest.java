package dev.claudelib.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.claudelib.api.action.ActionArgs;
import dev.claudelib.api.action.ActionFlag;
import dev.claudelib.api.action.ActionScript;
import dev.claudelib.api.action.ActionType;
import dev.claudelib.api.menu.ConfigError;
import dev.claudelib.api.menu.Menu;
import dev.claudelib.api.menu.MenuContext;
import dev.claudelib.api.menu.MenuDefinition;
import dev.claudelib.core.action.ActionRegistryImpl;
import dev.claudelib.core.action.CompiledAction;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class ActionsTest extends CoreTestBase {

    private Ctx ctx(PlayerMock player, MenuContext context) {
        MenuDefinition def = Menu.builder(owner, "t").title("t").rows(1).build();
        return Ctx.of(core, player, def, context, null);
    }

    private AtomicReference<ActionArgs> captureType(ActionType.Builder builder) {
        AtomicReference<ActionArgs> got = new AtomicReference<>();
        core.actions().register(owner, builder.handler(c -> got.set(c.args())).build());
        return got;
    }

    // ---- ActionArgs ------------------------------------------------------------------------

    @Test
    void parsesFlagsLeniently() {
        ActionArgs a = ActionArgs.parse("entity.player.levelup -v:0.5 -p=2 --all -text:\"two words\"");
        assertEquals("entity.player.levelup", a.text());
        assertEquals(0.5f, a.decimal("v", 1f));
        assertEquals(2f, a.decimal("p", 1f));
        assertTrue(a.has("all"));
        assertEquals("two words", a.string("text", ""));
        assertFalse(a.has("missing"));
    }

    @Test
    void textKeepsNegativeNumbersEscapesAndSpacing() {
        ActionArgs a = ActionArgs.parse("-5 coins  lost \\-p:1 -silent tail");
        assertEquals("-5 coins  lost -p:1 tail", a.text());
        assertTrue(a.has("silent"));
        assertEquals(List.of("-5", "coins", "lost", "-p:1", "tail"), a.words());
        assertEquals(Optional.of("coins"), a.word(1));
    }

    @Test
    void switchCanBeTurnedOff() {
        assertFalse(ActionArgs.parse("x -all:false").has("all"));
        assertTrue(ActionArgs.parse("x -all:true").has("all"));
    }

    @Test
    void parsesDurations() {
        assertEquals(Optional.of(40), ActionArgs.parseTicks("40"));
        assertEquals(Optional.of(40), ActionArgs.parseTicks("2s"));
        assertEquals(Optional.of(30), ActionArgs.parseTicks("1.5s"));
        assertEquals(Optional.of(10), ActionArgs.parseTicks("500ms"));
        assertEquals(Optional.of(1200), ActionArgs.parseTicks("1m"));
        assertEquals(Optional.of(5), ActionArgs.parseTicks("5t"));
        assertTrue(ActionArgs.parseTicks("-1").isEmpty());
        assertTrue(ActionArgs.parseTicks("soon").isEmpty());
    }

    @Test
    void restrictedParseKeepsUnknownFlagsInText() {
        ActionArgs a = ActionArgs.parse("hi -p:2 -x:1", n -> n.equals("p") ? Optional.of("pitch") : Optional.empty());
        assertEquals("hi -x:1", a.text());
        assertEquals("2", a.flag("pitch").orElseThrow());
        assertEquals(List.of("-x:1"), a.ignoredFlags());
    }

    @Test
    void flagNamesAreValidatedAndClashesRejected() {
        assertThrows(IllegalArgumentException.class, () -> ActionFlag.toggle("1bad", ""));
        assertThrows(IllegalArgumentException.class, () -> ActionType.builder("x")
                .flag(ActionFlag.decimal("pitch", "", "p"))
                .flag(ActionFlag.decimal("power", "", "p")));
    }

    // ---- typed action types ----------------------------------------------------------------

    @Test
    void typedActionGetsCanonicalFlagsAndResolvedText() {
        AtomicReference<ActionArgs> got = captureType(ActionType.builder("heal")
                .flag(ActionFlag.decimal("amount", "", "a"))
                .flag(ActionFlag.toggle("silent", "", "s")));
        PlayerMock p = server.addPlayer("Steve");
        ctx(p, MenuContext.empty()).run("[testowner:heal] for {player} -a:4.5 -s");
        assertEquals("for Steve", got.get().text());
        assertEquals(4.5, got.get().decimal("amount", 0.0));
        assertTrue(got.get().has("silent"));
    }

    @Test
    void placeholderValuesCannotInjectFlags() {
        AtomicReference<ActionArgs> got = captureType(ActionType.builder("say")
                .flag(ActionFlag.toggle("all", "")));
        ctx(server.addPlayer(), MenuContext.builder().arg("x", "hello -all").build()).run("[testowner:say] {arg:x}");
        assertEquals("hello -all", got.get().text());
        assertFalse(got.get().has("all"));
    }

    @Test
    void flagValuesAreResolvedAndSanitized() {
        AtomicReference<ActionArgs> got = captureType(ActionType.builder("tp")
                .flag(ActionFlag.text("target", "")));
        ctx(server.addPlayer(), MenuContext.builder().arg("t", "Alex;op me").build())
                .run("[testowner:tp] -target:{arg:t}");
        assertEquals("Alexop me", got.get().string("target", ""));
    }

    @Test
    void badLiteralFlagValueIsAParseError() {
        core.actions().register(owner, ActionType.builder("n")
                .flag(ActionFlag.integer("times", "")).handler(c -> { }).build());
        assertThrows(ActionRegistryImpl.ActionParseException.class,
                () -> core.actions().parse("[testowner:n] -times:abc"));
        assertThrows(ActionRegistryImpl.ActionParseException.class,
                () -> core.actions().parse("[sound] ui.button.click -p:loud"));
    }

    @Test
    void unknownFlagIsAWarningWithSuggestion() throws Exception {
        CompiledAction a = core.actions().parse("[sound] ui.button.click -pich:2");
        assertEquals(1, a.warnings().size());
        assertTrue(a.warnings().get(0).contains("pitch"), a.warnings().get(0));
    }

    @Test
    void simpleActionsKeepFullArgumentButArgsParseLeniently() {
        AtomicReference<String> arg = new AtomicReference<>();
        AtomicReference<ActionArgs> args = new AtomicReference<>();
        core.actions().register(owner, "legacy", c -> {
            arg.set(c.argument());
            args.set(c.args());
        });
        ctx(server.addPlayer(), MenuContext.empty()).run("[testowner:legacy] ranked -party");
        assertEquals("ranked -party", arg.get());
        assertEquals("ranked", args.get().text());
        assertTrue(args.get().has("party"));
    }

    @Test
    void delayModifierAcceptsDurations() throws Exception {
        assertEquals(40, core.actions().parse("<delay=2s> [close]").delay());
    }

    @Test
    void typeLookupExposesBuiltinFlags() {
        ActionType sound = core.actions().type("sound").orElseThrow();
        assertEquals("pitch", sound.flag("p").orElseThrow().name());
        assertTrue(core.actions().type("bossbar").isPresent());
    }

    // ---- built-in actions with flags -------------------------------------------------------

    @Test
    void effectActionAppliesFlags() {
        PlayerMock p = server.addPlayer();
        ctx(p, MenuContext.empty()).run("[effect] speed -d:10s -a:1 -hide-particles");
        PotionEffect e = p.getPotionEffect(PotionEffectType.SPEED);
        assertTrue(e != null, "speed applied");
        assertEquals(200, e.getDuration());
        assertEquals(1, e.getAmplifier());
        assertFalse(e.hasParticles());

        ctx(p, MenuContext.empty()).run("[remove_effect] speed");
        assertTrue(p.getPotionEffect(PotionEffectType.SPEED) == null);
    }

    @Test
    void displayActionsTargetAllOrPermission() {
        PlayerMock a = server.addPlayer();
        PlayerMock b = server.addPlayer();
        ctx(a, MenuContext.empty()).run("[effect] haste -all");
        assertTrue(b.getPotionEffect(PotionEffectType.HASTE) != null);

        b.addAttachment(plugin, "vip", true);
        ctx(a, MenuContext.empty()).run("[effect] glowing -all -perm:vip");
        assertTrue(b.getPotionEffect(PotionEffectType.GLOWING) != null);
        assertTrue(a.getPotionEffect(PotionEffectType.GLOWING) == null);
    }

    @Test
    void bossbarShowsReplacesAndExpires() {
        PlayerMock p = server.addPlayer();
        Ctx ctx = ctx(p, MenuContext.empty());
        ctx.run("[bossbar] <red>Boss -c:red -o:10 -p:0.5 -d:1s -id:boss");
        var bar = core.displays().bar(p, "boss").orElseThrow();
        assertEquals(net.kyori.adventure.bossbar.BossBar.Color.RED, bar.color());
        assertEquals(net.kyori.adventure.bossbar.BossBar.Overlay.NOTCHED_10, bar.overlay());
        assertEquals(0.5f, bar.progress());

        ctx.run("[bossbar] Other -id:boss -d:0");
        assertTrue(core.displays().bar(p, "boss").orElseThrow() != bar);
        ticks(40);
        assertTrue(core.displays().bar(p, "boss").isPresent(), "-d:0 stays");
        ctx.run("[bossbar_hide] boss");
        assertTrue(core.displays().bar(p, "boss").isEmpty());

        ctx.run("[bossbar] Timer -d:1s -countdown");
        ticks(10);
        float half = core.displays().bar(p, "default").orElseThrow().progress();
        assertTrue(half > 0.3f && half < 0.7f, "progress " + half);
        ticks(12);
        assertTrue(core.displays().bar(p, "default").isEmpty());
    }

    @Test
    void titleAndSoundWithFlagsRun() {
        PlayerMock p = server.addPlayer();
        Ctx ctx = ctx(p, MenuContext.empty());
        ctx.run("[title] <gold>Hi;<gray>{player} -in:5 -stay:2s -out:5");
        ctx.run("[title] Old;Style;10;40;10");
        ctx.run("[sound] entity.player.levelup -v:0.5 -p:2 -s:ui");
        ctx.run("[actionbar] <green>Ready -d:5s");
        ticks(120);
    }

    // ---- standalone scripts ----------------------------------------------------------------

    @Test
    void scriptCollectsErrorsAndRunsGoodLines() {
        AtomicReference<String> got = new AtomicReference<>();
        core.actions().register(owner, "echo", c -> got.set(c.argument()));
        ActionScript s = core.actions().compile(owner, "[testowner:echo] {arg:n} kills, {player}",
                "[mesage] typo", "[sound] x -pich:2", "[other:missing]");
        assertFalse(s.valid());
        List<ConfigError> errors = s.errors();
        assertEquals(ConfigError.Severity.ERROR, errors.get(0).severity());
        assertEquals("actions[1]", errors.get(0).path());
        assertTrue(errors.stream().anyMatch(e -> e.path().equals("actions[2]")
                && e.severity() == ConfigError.Severity.WARNING));
        assertTrue(errors.stream().anyMatch(e -> e.path().equals("actions[3]")));

        s.run(server.addPlayer("Alex"), MenuContext.builder().arg("n", "5").build());
        assertEquals("5 kills, Alex", got.get());
    }

    @Test
    void scriptOutsideMenuHasVirtualMenuAndOpensOwnerMenus() {
        load("""
                menu_title: Owner menu
                rows: 1
                """);
        PlayerMock p = server.addPlayer();
        AtomicReference<String> menuId = new AtomicReference<>();
        core.actions().register(owner, "where", c -> menuId.set(c.menu().id().toString()));
        core.actions().run(owner, p, "[testowner:where]", "[page] next", "[refresh]", "[open] test");
        assertEquals("testowner:" + ActionRegistryImpl.STANDALONE_MENU_ID, menuId.get());
        ticks(1);
        assertTrue(core.menus().sessionImpl(p).isPresent(), "[open] opened the owner's menu");
    }

    @Test
    void scriptRunFromAnotherThreadRunsOnMain() throws Exception {
        AtomicReference<Boolean> onMain = new AtomicReference<>();
        core.actions().register(owner, "thread", c -> onMain.set(org.bukkit.Bukkit.isPrimaryThread()));
        ActionScript s = core.actions().compile(owner, List.of("[testowner:thread]"));
        PlayerMock p = server.addPlayer();
        CompletableFuture.runAsync(() -> s.run(p)).get();
        assertEquals(null, onMain.get());
        ticks(1);
        assertEquals(Boolean.TRUE, onMain.get());
    }

    @Test
    void scriptIsAClickAction() {
        AtomicReference<String> got = new AtomicReference<>();
        core.actions().register(owner, "echo", c -> got.set(c.argument()));
        ActionScript s = core.actions().compile(owner, "[testowner:echo] in {menu_id}");
        core.actions().run(s, ctx(server.addPlayer(), MenuContext.empty()));
        assertEquals("in testowner:t", got.get());
    }

    @Test
    void parserReportsUnknownFlagWarningWithLine() {
        var outcome = parse("""
                menu_title: x
                rows: 1
                items:
                  a:
                    material: STONE
                    slot: 0
                    click_commands:
                      - "[sound] ui.button.click -pitchh:2"
                """);
        assertTrue(outcome.errors().stream().anyMatch(e -> e.severity() == ConfigError.Severity.WARNING
                && e.message().contains("-pitchh:2") && e.line() == 8), () -> outcome.errors().toString());
    }

    @Test
    void ofFactoryNormalizesNames() {
        assertTrue(ActionArgs.of("", Map.of("ALL", "true")).has("all"));
    }
}
