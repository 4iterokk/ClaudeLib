package dev.claudelib.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.claudelib.api.menu.MenuId;
import dev.claudelib.api.menu.MenuSession;
import dev.claudelib.api.menu.OpenResult;
import dev.claudelib.core.item.MenuItemMarker;
import dev.claudelib.core.menu.Holders;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** CLAUDE.md §7: these must never regress. */
class SafetyTest extends CoreTestBase {

    private final AtomicInteger clicks = new AtomicInteger();
    private PlayerMock player;
    private MenuId id;

    @BeforeEach
    void openMenu() {
        core.actions().register(owner, "count", c -> clicks.incrementAndGet());
        load("""
                id: safe
                menu_title: Safe
                rows: 3
                items:
                  gem:
                    material: DIAMOND
                    slot: 13
                    click_commands: ["[testowner:count]"]
                  other:
                    material: EMERALD
                    slot: 0
                    click_commands: ["[open] second"]
                """);
        load("""
                id: second
                menu_title: Second
                rows: 1
                items:
                  back: { material: ARROW, slot: 0, click_commands: ["[back]"] }
                """);
        id = MenuId.of(owner, "safe");
        player = server.addPlayer();
        assertEquals(OpenResult.OPENED, core.menus().open(player, id));
    }

    private boolean menuOpen() {
        var top = player.getOpenInventory().getTopInventory();
        return top != null && Holders.menu(top) != null;
    }

    @ParameterizedTest
    @EnumSource(value = ClickType.class, names = {"LEFT", "RIGHT", "SHIFT_LEFT", "SHIFT_RIGHT", "MIDDLE",
            "NUMBER_KEY", "DOUBLE_CLICK", "DROP", "CONTROL_DROP", "SWAP_OFFHAND", "CREATIVE"})
    void everyClickIsCancelledInTopAndBottomInventory(ClickType type) {
        int topSize = player.getOpenInventory().getTopInventory().getSize();
        player.getInventory().setItem(5, new ItemStack(Material.STONE, 3));
        for (int raw : new int[] {13, 1, topSize + 5, topSize + 30}) {
            InventoryClickEvent e = click(player, raw, type);
            assertTrue(e.isCancelled(), type + " at " + raw + " was not cancelled");
            ticks(3);
        }
    }

    @Test
    void dragIsCancelled() {
        InventoryDragEvent drag = new InventoryDragEvent(player.getOpenInventory(), null,
                new ItemStack(Material.STONE), false, Map.of(13, new ItemStack(Material.STONE)));
        server.getPluginManager().callEvent(drag);
        assertTrue(drag.isCancelled());
    }

    @Test
    void renderedItemsAreMarkedAndNeverReachThePlayer() {
        ItemStack gem = player.getOpenInventory().getTopInventory().getItem(13);
        assertEquals(Material.DIAMOND, gem.getType());
        assertTrue(MenuItemMarker.isMarked(gem));
        click(player, 13, ClickType.SHIFT_LEFT);
        for (ItemStack s : player.getInventory().getContents()) {
            assertFalse(MenuItemMarker.isMarked(s));
        }
    }

    @Test
    void leakedItemsArePurgedOnJoinAndClose() {
        ItemStack leaked = player.getOpenInventory().getTopInventory().getItem(13).clone();
        player.getInventory().addItem(leaked);
        player.closeInventory();
        ticks(1);
        assertFalse(player.getInventory().contains(Material.DIAMOND));

        player.getInventory().addItem(leaked);
        server.getPluginManager().callEvent(new PlayerJoinEvent(player, net.kyori.adventure.text.Component.empty()));
        assertFalse(player.getInventory().contains(Material.DIAMOND));
    }

    @Test
    void clickActionsRunWithGlobalCooldown() {
        click(player, 13, ClickType.LEFT);
        click(player, 13, ClickType.LEFT); // same tick: ignored by click-cooldown-ticks
        assertEquals(1, clicks.get());
        ticks(3);
        click(player, 13, ClickType.LEFT);
        assertEquals(2, clicks.get());
        click(player, 13 + 27, ClickType.LEFT); // bottom inventory: cancelled, no action
        ticks(3);
        assertEquals(2, clicks.get());
    }

    @Test
    void openingFromAClickIsDeferredToNextTickAndBackWorks() {
        MenuSession first = core.menus().session(player).orElseThrow();
        click(player, 0, ClickType.LEFT);
        assertSame(first, core.menus().session(player).orElseThrow(), "must not switch inside the click event");
        ticks(1);
        MenuSession second = core.menus().session(player).orElseThrow();
        assertEquals("second", second.menu().id().key());
        assertFalse(first.isOpen());
        assertEquals(1, second.history().size());

        ticks(3);
        click(player, 0, ClickType.LEFT); // [back]
        ticks(1);
        assertEquals("safe", core.menus().session(player).orElseThrow().menu().id().key());
        assertTrue(menuOpen());
    }

    @Test
    void owningPluginDisableClosesSessionsAndUnregisters() {
        server.getPluginManager().disablePlugin(owner);
        assertTrue(core.menus().session(player).isEmpty());
        assertFalse(menuOpen());
        assertTrue(core.menus().find(id).isEmpty());
    }

    @Test
    void claudeLibDisableClosesSessions() {
        server.getPluginManager().disablePlugin(plugin);
        assertFalse(menuOpen());
    }

    @Test
    void playerCloseEndsSession() {
        MenuSession s = core.menus().session(player).orElseThrow();
        player.closeInventory();
        assertFalse(s.isOpen());
        assertTrue(core.menus().session(player).isEmpty());
    }
}
