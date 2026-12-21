package dev.claudelib.core.hologram;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.claudelib.api.hologram.Hologram;
import dev.claudelib.api.hologram.HologramDefinition;
import dev.claudelib.api.hologram.HologramLine;
import dev.claudelib.api.hologram.HologramSettings;
import dev.claudelib.api.menu.TextFormat;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class HologramSettingsTest {

    private ServerMock server;
    private Plugin owner;
    private World world;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        owner = MockBukkit.createMockPlugin("TestOwner");
        world = server.addSimpleWorld("world");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    /** Backend stub that counts line updates instead of touching entities. */
    private static final class CountingHologram extends BaseHologram {
        int updates;
        int spawns;

        CountingHologram(HologramDefinition def) {
            super(null, def, null);
        }

        @Override
        protected void spawn() {
            spawns++;
        }

        @Override
        protected void despawn() {
        }

        @Override
        protected void updateLine(int index) {
            updates++;
        }

        @Override
        protected void applyVisibility(Player player) {
        }
    }

    private CountingHologram hologram(int updateRange) {
        return new CountingHologram(Hologram.builder(owner, "test")
                .location(new Location(world, 0, 64, 0))
                .line("Online: %server_online%")
                .updateInterval(20)
                .updateRange(updateRange)
                .build());
    }

    private PlayerMock playerAt(double x) {
        PlayerMock player = server.addPlayer();
        player.teleport(new Location(world, x, 64, 0));
        return player;
    }

    @Test
    void builderStoresUpdateRange() {
        assertEquals(16, hologram(16).settings().updateRange());
        assertEquals(0, HologramSettings.defaults().updateRange());
        assertEquals(16, hologram(16).settings().toBuilder().build().updateRange());
        assertThrows(IllegalArgumentException.class, () -> HologramSettings.builder().updateRange(-1).build());
    }

    @Test
    void constructorWithoutUpdateRangeStillWorks() {
        HologramSettings s = new HologramSettings(0.27, 0.55, 48, 20, true, TextFormat.AUTO,
                Display.Billboard.CENTER, null, false, false, 1f, TextDisplay.TextAlignment.CENTER, 1.5f);
        assertEquals(0, s.updateRange());
        assertEquals(20, s.updateInterval());
    }

    @Test
    void inUpdateRangeChecksDistanceAndWorld() {
        CountingHologram h = hologram(16);
        assertTrue(h.inUpdateRange(playerAt(10)));
        assertFalse(h.inUpdateRange(playerAt(20)));
        PlayerMock elsewhere = server.addPlayer();
        elsewhere.teleport(new Location(server.addSimpleWorld("other"), 0, 64, 0));
        assertFalse(h.inUpdateRange(elsewhere));
        assertTrue(hologram(0).inUpdateRange(playerAt(5000)));
    }

    @Test
    void timedRefreshSkippedWhileNobodyIsInRange() {
        CountingHologram h = hologram(16);
        playerAt(30);
        h.tick(20);
        assertEquals(0, h.updates);

        playerAt(8);
        h.tick(40);
        assertEquals(1, h.updates);

        h.tick(41); // not an interval tick
        assertEquals(1, h.updates);
    }

    @Test
    void zeroRangeAlwaysRefreshes() {
        CountingHologram h = hologram(0);
        h.tick(20);
        assertEquals(1, h.updates);
    }

    @Test
    void lineHeightOverridesDefaultsAndZeroKeepsThem() {
        CountingHologram h = new CountingHologram(Hologram.builder(owner, "heights")
                .location(new Location(world, 0, 64, 0))
                .line(HologramLine.text("a", 0.5))
                .line(HologramLine.text("b"))
                .line(HologramLine.item(new ItemStack(Material.DIAMOND), 1.0))
                .line(HologramLine.item(new ItemStack(Material.EMERALD)))
                .build());
        assertEquals(0.5, h.height(0), 1e-9);
        assertEquals(0.27, h.height(1), 1e-9);
        assertEquals(1.0, h.height(2), 1e-9);
        assertEquals(0.55, h.height(3), 1e-9);
        assertEquals(-(0.5 + 0.27 + 1.0), h.bottoms()[2], 1e-9);
        assertThrows(IllegalArgumentException.class, () -> HologramLine.text("x", -1));
        assertEquals(new HologramLine.Text("x"), HologramLine.text("x"));
    }

    @Test
    void changingOnlyALineHeightRespawns() {
        CountingHologram h = hologram(0);
        h.setLines(List.of(HologramLine.text("Online: %server_online%", 0.6)));
        assertEquals(1, h.spawns);
        assertEquals(0, h.updates);

        h.setLines(List.of(HologramLine.text("changed", 0.6)));
        assertEquals(1, h.spawns);
        assertEquals(1, h.updates);
    }
}
