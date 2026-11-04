package dev.claudelib.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.claudelib.api.menu.ClickKind;
import dev.claudelib.api.menu.ConfigError;
import dev.claudelib.api.menu.MenuDefinition;
import dev.claudelib.api.menu.MenuItemDefinition;
import dev.claudelib.core.parse.MenuParser;
import java.util.List;
import java.util.Optional;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.junit.jupiter.api.Test;

class MenuParserTest extends CoreTestBase {

    static final String KITS = """
            id: kits
            menu_title: "<gradient:#ff5555:#ffaa00>Kits</gradient> <gray>({page}/{max_page})"
            size: 54
            inventory_type: CHEST
            text_format: auto
            open_command: [kits, kit]
            register_command: true
            update_interval: 20
            open_sound: "minecraft:block.chest.open 1 1"
            args: [target]
            args_usage_message: "<red>Usage: /kits <player>"
            open_requirement:
              requirements:
                perm:
                  type: has permission
                  permission: duels.kits
              deny_commands:
                - "[message] <red>No permission."
            open_commands:
              - "[sound] ui.button.click"
            close_commands: []
            pagination:
              slots: "10-16,19-25,28-34"
              source: claudeduels:kits
            items:
              filler:
                material: GRAY_STAINED_GLASS_PANE
                slots: [0-9, 17, 18, 26, 27, 35, 36-53]
                display_name: " "
                hide_tooltip: true
                priority: 100
              close:
                material: BARRIER
                slot: 49
                display_name: "<red>Close"
                click_commands:
                  - "[close]"
              next_page:
                material: ARROW
                slot: 53
                display_name: "<yellow>Next page"
                view_requirement:
                  requirements:
                    has_next: { type: has next page }
                click_commands:
                  - "[page] next"
              profile:
                material: PLAYER_HEAD
                skull_owner: "{player}"
                slot: 4
                update: true
                display_name: "<aqua>{player}"
                lore:
                  - "<gray>Wins: <white>%duels_wins%"
                  - ""
                left_click_commands:
                  - "[open] stats {player}"
                right_click_commands:
                  - "[open] settings"
                click_requirement:
                  requirements:
                    cooldown: { type: cooldown, key: profile, ticks: 10 }
                  deny_commands:
                    - "[actionbar] <red>Slow down!"
              vip_kit:
                material: DIAMOND_SWORD
                slot: 22
                priority: 1
                amount: 1
                display_name: "<gold><bold>VIP Kit"
                lore: ["<gray>Only for VIPs"]
                enchantments:
                  - "sharpness:5"
                item_flags: [HIDE_ENCHANTS, HIDE_ATTRIBUTES]
                unbreakable: true
                glow: true
                custom_model_data: 1001
                item_model: "claudeduels:vip_sword"
                view_requirement:
                  requirements:
                    vip: { type: has permission, permission: duels.vip }
                click_commands:
                  - "[console] kit give {player} vip"
                  - "[message] <green>VIP kit selected"
                  - "[close]"
            """;

    @Test
    void parsesTheReferenceExample() {
        MenuParser.Outcome o = parse(KITS);
        assertTrue(o.menu().isPresent(), () -> o.errors().toString());
        assertTrue(o.errors().stream().noneMatch(e -> e.severity() == ConfigError.Severity.ERROR), o.errors()::toString);
        MenuDefinition def = o.menu().get();
        assertEquals("testowner:kits", def.id().toString());
        assertEquals(54, def.size());
        assertEquals(List.of("kits", "kit"), def.openCommands());
        assertEquals(List.of("target"), def.args());
        assertEquals(20, def.updateInterval());
        assertEquals(21, def.pagination().orElseThrow().slots().size());
        assertEquals(5, def.items().size());

        MenuItemDefinition vip = def.item("vip_kit").orElseThrow();
        assertEquals(Material.DIAMOND_SWORD, vip.item().material().orElseThrow());
        assertEquals(5, vip.item().enchantments().get(Enchantment.SHARPNESS));
        assertTrue(vip.item().flags().contains(ItemFlag.HIDE_ENCHANTS));
        assertTrue(vip.item().unbreakable());
        assertEquals(Optional.of(true), vip.item().glow());
        assertEquals(Optional.of(1001), vip.item().customModelData());

        MenuItemDefinition profile = def.item("profile").orElseThrow();
        assertTrue(profile.update());
        assertTrue(profile.clickRequirement().isPresent());
        assertEquals(1, profile.handlers().get(ClickKind.LEFT).actions().size());
        assertEquals(1, profile.handlers().get(ClickKind.RIGHT).actions().size());

        // The pagination source is not registered in this test: only a warning.
        assertTrue(o.errors().stream().anyMatch(e -> e.path().equals("pagination.source")
                && e.severity() == ConfigError.Severity.WARNING));
    }

    @Test
    void badItemIsSkippedWithLineAndSuggestion() {
        MenuParser.Outcome o = parse("""
                menu_title: Test
                rows: 1
                items:
                  good: { material: STONE, slot: 0 }
                  bad:
                    material: STONEE
                    slot: 1
                """);
        MenuDefinition def = o.menu().orElseThrow();
        assertEquals(1, def.items().size());
        ConfigError err = o.errors().stream().filter(e -> e.severity() == ConfigError.Severity.ERROR)
                .findFirst().orElseThrow();
        assertEquals(6, err.line());
        assertEquals("items.bad.material", err.path());
        assertTrue(err.hint().orElse("").contains("STONE"), err::toString);
        assertTrue(err.toString().startsWith("ERROR test.yml:6 items.bad.material:"), err::toString);
    }

    @Test
    void menuLevelErrorPreventsRegistration() {
        MenuParser.Outcome o = parse("""
                menu_title: Test
                size: 10
                """);
        assertTrue(o.menu().isEmpty());
        assertEquals(2, o.errors().get(0).line());
    }

    @Test
    void sizeAndRowsAreExclusive() {
        assertTrue(parse("menu_title: x\nsize: 9\nrows: 1\n").menu().isEmpty());
    }

    @Test
    void missingTitleIsAnError() {
        MenuParser.Outcome o = parse("rows: 1\n");
        assertTrue(o.menu().isEmpty());
        assertTrue(o.errors().stream().anyMatch(e -> e.path().equals("menu_title")));
    }

    @Test
    void unknownActionSuggestsTheClosestOne() {
        MenuParser.Outcome o = parse("""
                menu_title: x
                rows: 1
                items:
                  a:
                    material: STONE
                    slot: 0
                    click_commands: ["[mesage] hi"]
                """);
        ConfigError err = o.errors().stream().filter(e -> e.severity() == ConfigError.Severity.ERROR)
                .findFirst().orElseThrow();
        assertEquals(7, err.line());
        assertTrue(err.hint().orElse("").contains("message"), err::toString);
        assertTrue(o.menu().orElseThrow().items().isEmpty());
    }

    @Test
    void unregisteredNamespacedActionIsOnlyAWarning() {
        MenuParser.Outcome o = parse("""
                menu_title: x
                rows: 1
                items:
                  a: { material: STONE, slot: 0, click_commands: ["[otherplugin:thing] arg"] }
                """);
        assertEquals(1, o.menu().orElseThrow().items().size());
        assertTrue(o.errors().stream().allMatch(e -> e.severity() == ConfigError.Severity.WARNING));
        assertFalse(o.errors().isEmpty());
    }

    @Test
    void unknownKeyWarnsWithSuggestion() {
        MenuParser.Outcome o = parse("menu_title: x\nrows: 1\nupdate_intervl: 5\n");
        assertTrue(o.menu().isPresent());
        ConfigError w = o.errors().get(0);
        assertEquals(ConfigError.Severity.WARNING, w.severity());
        assertEquals(3, w.line());
        assertTrue(w.hint().orElse("").contains("update_interval"));
    }

    @Test
    void unknownRequirementTypeSuggests() {
        MenuParser.Outcome o = parse("""
                menu_title: x
                rows: 1
                open_requirement:
                  requirements:
                    p: { type: has permision, permission: a }
                """);
        assertTrue(o.menu().isEmpty());
        assertTrue(o.errors().get(0).hint().orElse("").contains("has permission"), o.errors()::toString);
    }

    @Test
    void yamlSyntaxErrorReportsLine() {
        MenuParser.Outcome o = parse("menu_title: x\nitems:\n  a: [unclosed\n");
        assertTrue(o.menu().isEmpty());
        assertTrue(o.errors().get(0).line() >= 3, o.errors()::toString);
    }

    @Test
    void slotOutsideMenuIsAnItemError() {
        MenuParser.Outcome o = parse("menu_title: x\nrows: 1\nitems:\n  a: { material: STONE, slot: 9 }\n");
        assertTrue(o.menu().orElseThrow().items().isEmpty());
    }

    @Test
    void sourceTemplateBecomesEntryTemplate() {
        MenuParser.Outcome o = parse("""
                menu_title: x
                rows: 2
                pagination: { slots: "0-8", source: a:b }
                items:
                  entry: { material: source, display_name: "{item:name}" }
                """);
        MenuDefinition def = o.menu().orElseThrow();
        assertTrue(def.items().isEmpty());
        assertTrue(def.pagination().orElseThrow().entryTemplate().isPresent());
    }

    @Test
    void defaultIdComesFromFileName() {
        assertEquals("my_menu", MenuParser.defaultId("My Menu.yml"));
    }
}
