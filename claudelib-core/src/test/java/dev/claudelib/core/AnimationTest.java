package dev.claudelib.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.claudelib.api.item.ItemTemplate;
import dev.claudelib.api.menu.ConfigError;
import dev.claudelib.api.menu.Menu;
import dev.claudelib.api.menu.MenuAnimation;
import dev.claudelib.api.menu.MenuDefinition;
import dev.claudelib.api.menu.MenuId;
import dev.claudelib.api.menu.MenuItem;
import dev.claudelib.api.menu.MenuParseException;
import dev.claudelib.api.menu.MenuSession;
import dev.claudelib.core.parse.MenuParser;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class AnimationTest extends CoreTestBase {

    private static final String MENU = """
            id: anim
            menu_title: "Animated"
            rows: 3
            animation:
              frames:
                0: [13]
                2: "12,14"
                5: [10-11, 15-16]
              skip_on_click: %s
              finish_commands:
                - "[set_state] done=yes"
            items:
              filler: { material: GRAY_STAINED_GLASS_PANE, slots: [0-26], priority: 100 }
              center:
                material: DIAMOND
                slot: 13
                click_commands: ["[set_state] clicked=yes"]
              left: { material: EMERALD, slot: 12 }
              right: { material: EMERALD, slot: 14 }
              wide: { material: GOLD_INGOT, slots: [10, 11, 15, 16] }
            """;

    private MenuSession open(boolean skipOnClick) {
        load(MENU.formatted(skipOnClick));
        PlayerMock p = server.addPlayer();
        core.menus().open(p, MenuId.of(owner, "anim"));
        return core.menus().session(p).orElseThrow();
    }

    private static Material type(Inventory inv, int slot) {
        return inv.getItem(slot) == null ? null : inv.getItem(slot).getType();
    }

    @Test
    void parsesFramesSortedByTick() {
        MenuParser.Outcome o = parse(MENU.formatted(true));
        MenuAnimation a = o.menu().orElseThrow().animation().orElseThrow();
        assertEquals(List.of(0, 2, 5), a.frames().stream().map(MenuAnimation.Frame::tick).toList());
        assertEquals(List.of(10, 11, 15, 16), a.frames().get(2).slots());
        assertEquals(5, a.duration());
        assertEquals(1, a.finishActions().size());
    }

    @Test
    void revealsSlotsFrameByFrame() {
        MenuSession s = open(true);
        Inventory inv = s.inventory();
        assertTrue(s.isAnimating());
        assertEquals(Material.DIAMOND, type(inv, 13));       // tick 0: at once
        assertNull(inv.getItem(12));                         // tick 2: not yet
        assertNull(inv.getItem(10));
        assertEquals(Material.GRAY_STAINED_GLASS_PANE, type(inv, 0)); // unlisted: at once

        ticks(2);
        assertEquals(Material.EMERALD, type(inv, 12));
        assertEquals(Material.EMERALD, type(inv, 14));
        assertNull(inv.getItem(10));

        ticks(3);
        assertEquals(Material.GOLD_INGOT, type(inv, 10));
        assertEquals(Material.GOLD_INGOT, type(inv, 16));
        assertFalse(s.isAnimating());
        assertEquals("yes", s.state("done").orElse(null));
        assertEquals(0, core.animations().playingCount());
    }

    @Test
    void clickSkipsAnimationAndIsConsumed() {
        MenuSession s = open(true);
        PlayerMock p = (PlayerMock) s.player();
        click(p, 13, ClickType.LEFT);
        assertFalse(s.isAnimating());
        assertEquals(Material.GOLD_INGOT, type(s.inventory(), 10));
        assertEquals("yes", s.state("done").orElse(null));
        assertTrue(s.state("clicked").isEmpty(), "skip click must not trigger the item");
        ticks(5);
        click(p, 13, ClickType.LEFT);
        assertEquals("yes", s.state("clicked").orElse(null));
    }

    @Test
    void hiddenSlotsAreNotClickableWithoutSkip() {
        MenuSession s = open(false);
        PlayerMock p = (PlayerMock) s.player();
        click(p, 12, ClickType.LEFT); // hidden
        assertTrue(s.isAnimating());
        assertTrue(s.itemKeyAt(12).isEmpty());
        ticks(3);
        click(p, 13, ClickType.LEFT); // visible since tick 0
        assertEquals("yes", s.state("clicked").orElse(null));
    }

    @Test
    void refreshKeepsHiddenSlotsHidden() {
        MenuSession s = open(true);
        s.refresh();
        assertNull(s.inventory().getItem(12));
        assertTrue(s.isAnimating());
    }

    @Test
    void closeStopsAnimationWithoutFinishActions() {
        MenuSession s = open(true);
        s.close();
        ticks(1);
        assertFalse(s.isAnimating());
        assertEquals(0, core.animations().playingCount());
        ticks(10);
        assertTrue(s.state("done").isEmpty());
    }

    @Test
    void placeholderShownUntilReveal() {
        load("""
                id: ph
                menu_title: "P"
                rows: 1
                animation:
                  frames: { 3: [4] }
                  placeholder: { material: BLACK_STAINED_GLASS_PANE, display_name: " " }
                items:
                  star: { material: NETHER_STAR, slot: 4 }
                """);
        PlayerMock p = server.addPlayer();
        core.menus().open(p, MenuId.of(owner, "ph"));
        MenuSession s = core.menus().session(p).orElseThrow();
        assertEquals(Material.BLACK_STAINED_GLASS_PANE, type(s.inventory(), 4));
        assertTrue(s.itemKeyAt(4).isEmpty());
        ticks(3);
        assertEquals(Material.NETHER_STAR, type(s.inventory(), 4));
    }

    @Test
    void menusWithoutAnimationAreUnchanged() {
        load("""
                id: plain
                menu_title: "Plain"
                rows: 1
                items:
                  a: { material: STONE, slot: 0 }
                """);
        PlayerMock p = server.addPlayer();
        core.menus().open(p, MenuId.of(owner, "plain"));
        MenuSession s = core.menus().session(p).orElseThrow();
        assertFalse(s.isAnimating());
        assertEquals(Material.STONE, type(s.inventory(), 0));
        assertEquals(0, core.animations().playingCount());
    }

    @Test
    void badAnimationDoesNotPreventRegistration() {
        MenuParser.Outcome o = parse("""
                menu_title: "Bad"
                rows: 1
                animation:
                  frames:
                    abc: [1]
                    2: [99]
                  sound: "not a sound !"
                items:
                  a: { material: STONE, slot: 0 }
                """);
        assertTrue(o.menu().isPresent());
        assertTrue(o.menu().get().animation().isEmpty());
        assertTrue(o.errors().stream().anyMatch(e -> e.path().equals("animation.frames.abc")));
        assertTrue(o.errors().stream().anyMatch(e -> e.path().equals("animation.frames.2")
                && e.severity() == ConfigError.Severity.ERROR));
    }

    @Test
    void duplicateSlotWarnsAndEarliestWins() {
        MenuParser.Outcome o = parse("""
                menu_title: "Dup"
                rows: 1
                animation:
                  frames: { 1: [3], 4: [3, 5] }
                items:
                  a: { material: STONE, slots: [3, 5] }
                """);
        MenuAnimation a = o.menu().orElseThrow().animation().orElseThrow();
        assertEquals(List.of(3), a.frames().get(0).slots());
        assertEquals(List.of(5), a.frames().get(1).slots());
        assertTrue(o.errors().stream().anyMatch(e -> e.severity() == ConfigError.Severity.WARNING
                && e.path().equals("animation.frames.4")));
    }

    @Test
    void javaBuilderAnimation() {
        MenuDefinition def = Menu.builder(owner, "built")
                .title("Built")
                .rows(1)
                .animation(MenuAnimation.builder().frame(0, 0).frame(2, "1-2")
                        .placeholder(ItemTemplate.of(Material.BLACK_STAINED_GLASS_PANE)).build())
                .item(MenuItem.builder().slots(0, 1, 2).item(ItemTemplate.of(Material.STONE)))
                .build();
        core.menus().register(def);
        PlayerMock p = server.addPlayer();
        core.menus().open(p, def.id());
        MenuSession s = core.menus().session(p).orElseThrow();
        assertEquals(Material.STONE, type(s.inventory(), 0));
        assertEquals(Material.BLACK_STAINED_GLASS_PANE, type(s.inventory(), 1));
        s.skipAnimation();
        assertEquals(Material.STONE, type(s.inventory(), 2));
        assertNotNull(s.inventory().getItem(1));

        assertThrows(MenuParseException.class, () -> Menu.builder(owner, "oob").title("x").rows(1)
                .animation(MenuAnimation.builder().frame(1, 40).build()).build());
    }
}
