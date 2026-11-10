package dev.claudelib.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.claudelib.api.menu.MenuDefinition;
import dev.claudelib.api.menu.MenuId;
import dev.claudelib.core.menu.Holders;
import dev.claudelib.core.parse.MenuParser;
import java.io.StringReader;
import java.util.Optional;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

class MenuIdTest extends CoreTestBase {

    private MenuDefinition register(Plugin p, String fileName, String yaml) {
        var o = core.parser().parse(p, fileName, new StringReader(yaml), Optional.empty(),
                MenuParser.defaultId(fileName));
        assertTrue(o.menu().isPresent(), () -> o.errors().toString());
        core.menus().register(o.menu().get());
        return o.menu().get();
    }

    @Test
    void idDefaultsToFileNameAndCanBeOverridden() {
        assertEquals("shop_menu", register(owner, "Shop Menu.yml", "menu_title: x").id().key());
        assertEquals("shop", register(owner, "other.yml", "id: shop\nmenu_title: x").id().key());
    }

    @Test
    void resolvesBareIdOwnNamespaceFirstThenUniqueGlobal() {
        Plugin other = MockBukkit.createMockPlugin("OtherPlugin");
        register(other, "a.yml", "id: shop\nmenu_title: x");
        register(other, "b.yml", "id: dup\nmenu_title: x");
        register(owner, "c.yml", "id: dup\nmenu_title: x");

        assertEquals(MenuId.of(other, "shop"), core.menus().resolve("shop", "testowner").orElseThrow().id());
        assertEquals(MenuId.of(owner, "dup"), core.menus().resolve("dup", "testowner").orElseThrow().id());
        assertTrue(core.menus().resolve("dup", null).isEmpty(), "ambiguous bare id");
        assertEquals(MenuId.of(other, "dup"), core.menus().resolve("OtherPlugin:dup", null).orElseThrow().id());
        assertTrue(core.menus().resolve("missing", "testowner").isEmpty());
    }

    @Test
    void openActionUsesMenuId() {
        load("""
                id: start
                menu_title: Start
                rows: 1
                items:
                  go: { material: ARROW, slot: 0, click_commands: ["[open] target_menu"] }
                """);
        register(owner, "renamed.yml", "id: target_menu\nmenu_title: Target\nrows: 1");
        var player = server.addPlayer();
        core.menus().open(player, MenuId.of(owner, "start"));
        click(player, 0, ClickType.LEFT);
        ticks(2);
        var top = player.getOpenInventory().getTopInventory();
        assertEquals(MenuId.of(owner, "target_menu"), Holders.menu(top).session().menu().id());
    }
}
