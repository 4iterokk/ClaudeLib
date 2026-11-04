package dev.claudelib.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.claudelib.api.event.MenuCloseEvent;
import dev.claudelib.api.event.MenuOpenEvent;
import dev.claudelib.api.item.ItemTemplate;
import dev.claudelib.api.item.PageEntry;
import dev.claudelib.api.menu.CloseReason;
import dev.claudelib.api.menu.ContextKey;
import dev.claudelib.api.menu.Menu;
import dev.claudelib.api.menu.MenuContext;
import dev.claudelib.api.menu.MenuDefinition;
import dev.claudelib.api.menu.MenuId;
import dev.claudelib.api.menu.MenuItem;
import dev.claudelib.api.menu.MenuSession;
import dev.claudelib.api.menu.OpenResult;
import dev.claudelib.core.text.TextPipeline;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class SessionTest extends CoreTestBase {

    private void registerNumbers(int count) {
        core.items().registerSource(owner, "numbers", ctx -> IntStream.rangeClosed(1, count)
                .mapToObj(i -> PageEntry.of(Material.PAPER).field("n", String.valueOf(i)))
                .toList());
    }

    private String name(ItemStack stack) {
        return TextPipeline.plain(stack.getItemMeta().displayName());
    }

    @Test
    void paginationPagesAndEntryTemplate() {
        registerNumbers(25);
        load("""
                id: list
                menu_title: "Numbers {page}/{max_page}"
                rows: 2
                pagination: { slots: "0-9", source: testowner:numbers }
                items:
                  entry: { material: source, display_name: "#{item:n}" }
                  next:
                    material: ARROW
                    slot: 17
                    view_requirement: { requirements: { n: { type: has next page } } }
                    click_commands: ["[page] next"]
                """);
        PlayerMock p = server.addPlayer();
        core.menus().open(p, MenuId.of(owner, "list"));
        MenuSession s = core.menus().session(p).orElseThrow();
        assertEquals(3, s.maxPage());
        assertEquals("#1", name(s.inventory().getItem(0)));
        assertEquals(Material.ARROW, s.inventory().getItem(17).getType());

        click(p, 17, ClickType.LEFT);
        ticks(1);
        MenuSession now = core.menus().session(p).orElseThrow();
        assertEquals(2, now.page());
        assertEquals("#11", name(now.inventory().getItem(0)));

        now.setPage(3);
        ticks(1);
        now = core.menus().session(p).orElseThrow();
        assertEquals("#21", name(now.inventory().getItem(0)));
        assertEquals(null, now.inventory().getItem(5)); // only 25 entries
        assertEquals(null, now.inventory().getItem(17)); // no next page
    }

    @Test
    void pageEntryClickRunsItsHandler() {
        AtomicInteger clicked = new AtomicInteger();
        MenuDefinition def = Menu.builder(owner, "inline").title("x").rows(1)
                .pagination(dev.claudelib.api.menu.PaginationSettings.of("0-8",
                        ctx -> List.of(PageEntry.of(Material.STONE).onClick(c -> clicked.incrementAndGet()))))
                .build();
        PlayerMock p = server.addPlayer();
        assertEquals(OpenResult.OPENED, core.menus().open(p, def, MenuContext.empty()));
        click(p, 0, ClickType.LEFT);
        assertEquals(1, clicked.get());
    }

    @Test
    void priorityAndViewRequirementsPickTheItem() {
        load("""
                id: prio
                menu_title: x
                rows: 1
                items:
                  vip:
                    material: DIAMOND
                    slot: 0
                    priority: 1
                    view_requirement: { requirements: { p: { type: has permission, permission: vip } } }
                  normal: { material: COAL, slot: 0, priority: 2 }
                  filler: { material: GLASS_PANE, slots: "0-8", priority: 100 }
                """);
        PlayerMock p = server.addPlayer();
        core.menus().open(p, MenuId.of(owner, "prio"));
        MenuSession s = core.menus().session(p).orElseThrow();
        assertEquals(Material.COAL, s.inventory().getItem(0).getType());
        assertEquals(Material.GLASS_PANE, s.inventory().getItem(1).getType());
        p.addAttachment(plugin, "vip", true);
        s.refresh();
        assertEquals(Material.DIAMOND, s.inventory().getItem(0).getType());
        assertEquals("vip", s.itemKeyAt(0).orElseThrow());
    }

    @Test
    void openRequirementDeniesAndRunsDenyActions() {
        AtomicInteger denied = new AtomicInteger();
        core.actions().register(owner, "denied", c -> denied.incrementAndGet());
        load("""
                id: locked
                menu_title: x
                rows: 1
                open_requirement:
                  requirements: { p: { type: has permission, permission: nope } }
                  deny_commands: ["[testowner:denied]"]
                """);
        PlayerMock p = server.addPlayer();
        assertEquals(OpenResult.DENIED, core.menus().open(p, MenuId.of(owner, "locked")));
        assertEquals(1, denied.get());
        assertTrue(core.menus().session(p).isEmpty());
    }

    @Test
    void openEventCanCancel() {
        load("menu_title: x\nrows: 1\n");
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void on(MenuOpenEvent e) {
                e.setCancelled(true);
            }
        }, owner);
        assertEquals(OpenResult.CANCELLED, core.menus().open(server.addPlayer(), MenuId.of(owner, "test")));
    }

    @Test
    void contextArgsStateAndCloseActions() {
        AtomicInteger closed = new AtomicInteger();
        List<CloseReason> reasons = new ArrayList<>();
        core.actions().register(owner, "closed", c -> closed.incrementAndGet());
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void on(MenuCloseEvent e) {
                reasons.add(e.getReason());
            }
        }, owner);
        load("""
                id: ctx
                menu_title: "Hi {arg:target}"
                rows: 1
                args: [target]
                close_commands: ["[testowner:closed]"]
                items:
                  tab:
                    material: PAPER
                    slot: 0
                    display_name: "tab={state:tab} {ctx:arena}"
                    click_commands: ["[set_state] tab=2", "[refresh]"]
                """);
        ContextKey<String> arena = ContextKey.of("arena", String.class);
        PlayerMock p = server.addPlayer();
        core.menus().open(p, MenuId.of(owner, "ctx"),
                MenuContext.builder().arg("target", "Bob").put(arena, "Nether").build());
        MenuSession s = core.menus().session(p).orElseThrow();
        assertEquals("tab= Nether", name(s.inventory().getItem(0)));
        click(p, 0, ClickType.LEFT);
        assertEquals("tab=2 Nether", name(s.inventory().getItem(0)));
        assertEquals("2", s.state("tab").orElseThrow());

        p.closeInventory();
        assertEquals(1, closed.get());
        assertEquals(List.of(CloseReason.PLAYER), reasons);
    }

    @Test
    void switchingMenusDoesNotRunCloseActions() {
        AtomicInteger closed = new AtomicInteger();
        core.actions().register(owner, "closed", c -> closed.incrementAndGet());
        load("id: a\nmenu_title: A\nrows: 1\nclose_commands: [\"[testowner:closed]\"]\n");
        load("id: b\nmenu_title: B\nrows: 1\n");
        PlayerMock p = server.addPlayer();
        core.menus().open(p, MenuId.of(owner, "a"));
        core.menus().open(p, MenuId.of(owner, "b"));
        assertEquals(0, closed.get());
        assertEquals("b", core.menus().session(p).orElseThrow().menu().id().key());
        assertEquals(List.of(MenuId.of(owner, "a")), core.menus().session(p).orElseThrow().history());
    }

    @Test
    void javaBuilderMatchesYaml() {
        AtomicInteger yes = new AtomicInteger();
        MenuDefinition def = Menu.builder(owner, "confirm")
                .title("<red>Sure?")
                .rows(3)
                .item(MenuItem.builder().slot(11).item(ItemTemplate.of(Material.LIME_WOOL).name("<green>Yes"))
                        .onClick(ClickType.LEFT, c -> yes.incrementAndGet()))
                .item(MenuItem.builder().slot(15).item(ItemTemplate.of(Material.RED_WOOL).name("<red>No"))
                        .actions("[close]"))
                .build();
        core.menus().register(def);
        PlayerMock p = server.addPlayer();
        core.menus().open(p, def.id());
        click(p, 11, ClickType.RIGHT); // no RIGHT handler and no ANY handler → nothing
        assertEquals(0, yes.get());
        ticks(3);
        click(p, 11, ClickType.LEFT);
        assertEquals(1, yes.get());
        ticks(3);
        click(p, 15, ClickType.LEFT);
        ticks(1);
        assertTrue(core.menus().session(p).isEmpty());
    }

    @Test
    void reloadReopensFileMenus() throws Exception {
        java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("claudelib-menus");
        java.nio.file.Files.writeString(dir.resolve("r.yml"), "menu_title: One\nrows: 1\n");
        assertEquals(1, core.menus().loadDirectory(owner, dir).loaded().size());
        PlayerMock p = server.addPlayer();
        core.menus().open(p, MenuId.of(owner, "r"));
        java.nio.file.Files.writeString(dir.resolve("r.yml"), "menu_title: Two\nrows: 2\n");
        core.menus().reload(owner);
        MenuSession s = core.menus().session(p).orElseThrow();
        assertEquals(18, s.menu().size());
        assertFalse(s.menu().title().equals("One"));
    }

    @Test
    void openCommandIsRegistered() {
        load("id: cmd\nmenu_title: x\nrows: 1\nopen_command: [mymenu]\n");
        assertTrue(server.getCommandMap().getCommand("mymenu") != null);
        PlayerMock p = server.addPlayer();
        p.performCommand("mymenu");
        assertEquals("cmd", core.menus().session(p).orElseThrow().menu().id().key());
        core.menus().unregister(MenuId.of(owner, "cmd"));
        assertTrue(core.menus().session(p).isEmpty());
        p.performCommand("mymenu"); // stale command (if the map keeps it) must not open anything
        assertTrue(core.menus().session(p).isEmpty());
    }
}
