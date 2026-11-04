package dev.claudelib.core;

import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.claudelib.api.menu.ConfigError;
import dev.claudelib.api.menu.MenuDefinition;
import dev.claudelib.core.parse.MenuParser;
import java.io.StringReader;
import java.util.Optional;
import java.util.stream.Collectors;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.InventoryView;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

abstract class CoreTestBase {

    protected ServerMock server;
    protected ClaudeLibPlugin plugin;
    protected Core core;
    protected Plugin owner;

    @BeforeEach
    void setUpServer() {
        server = MockBukkit.mock();
        plugin = MockBukkit.load(ClaudeLibPlugin.class);
        core = plugin.core();
        owner = MockBukkit.createMockPlugin("TestOwner");
    }

    @AfterEach
    void tearDownServer() {
        MockBukkit.unmock();
    }

    protected MenuParser.Outcome parse(String yaml) {
        return core.parser().parse(owner, "test.yml", new StringReader(yaml), Optional.empty(), "test");
    }

    /** Parses and registers; fails the test on parse errors. */
    protected MenuDefinition load(String yaml) {
        MenuParser.Outcome o = parse(yaml);
        boolean errors = o.errors().stream().anyMatch(e -> e.severity() == ConfigError.Severity.ERROR);
        assertTrue(o.menu().isPresent() && !errors, () -> "Parse failed: "
                + o.errors().stream().map(ConfigError::toString).collect(Collectors.joining("\n")));
        // Pretend it came from a file so reload semantics apply.
        core.menus().register(o.menu().get());
        return o.menu().get();
    }

    protected InventoryClickEvent click(PlayerMock player, int rawSlot, ClickType type) {
        InventoryView view = player.getOpenInventory();
        InventoryType.SlotType slotType = rawSlot < view.getTopInventory().getSize()
                ? InventoryType.SlotType.CONTAINER : InventoryType.SlotType.CONTAINER;
        InventoryClickEvent event = type == ClickType.NUMBER_KEY
                ? new InventoryClickEvent(view, slotType, rawSlot, type, InventoryAction.HOTBAR_SWAP, 0)
                : new InventoryClickEvent(view, slotType, rawSlot, type, InventoryAction.PICKUP_ALL);
        server.getPluginManager().callEvent(event);
        return event;
    }

    protected void ticks(int n) {
        server.getScheduler().performTicks(n);
    }
}
