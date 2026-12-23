package dev.claudelib.core.hologram;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.claudelib.api.hologram.Hologram;
import dev.claudelib.api.hologram.HologramType;
import dev.claudelib.core.ClaudeLibPlugin;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** A modified client can claim to click any client-side entity id: the server has to check the distance. */
class HologramClickTest {

    private final List<Integer> clicks = new ArrayList<>();
    private ServerMock server;
    private HologramServiceImpl service;
    private World world;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        service = MockBukkit.load(ClaudeLibPlugin.class).core().holograms();
        world = server.addSimpleWorld("world");
        player = server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private BaseHologram hologram(HologramType type) {
        return new BaseHologram(service, Hologram.builder(MockBukkit.createMockPlugin("P" + type), "h").type(type)
                .location(new Location(world, 0, 66, 0)).lines("a", "b").onClick(c -> clicks.add(c.line())).build(), null) {
            @Override
            protected void spawn() {
            }

            @Override
            protected void despawn() {
            }

            @Override
            protected void updateLine(int index) {
            }

            @Override
            protected void applyVisibility(Player p) {
            }
        };
    }

    private void clickFrom(BaseHologram h, Location from, int line) {
        player.teleport(from);
        server.getScheduler().performTicks(5); // click cooldown
        service.click(player, new HologramServiceImpl.Target(h, line), false);
    }

    @Test
    void packetClicksNeedVanillaReach() {
        BaseHologram h = hologram(HologramType.PACKET);
        clickFrom(h, new Location(world, 3, 64, 0), 0);
        clickFrom(h, new Location(world, 0, 64, 3), 1);
        assertEquals(List.of(0, 1), clicks);

        clicks.clear();
        clickFrom(h, new Location(world, 8, 64, 0), 0);
        clickFrom(h, new Location(world, 0, 64, 40), 0);
        clickFrom(h, new Location(world, 0, 100, 0), 0);
        clickFrom(h, new Location(server.addSimpleWorld("other"), 0, 64, 0), 0);
        clickFrom(h, new Location(world, 1, 64, 0), 2); // line removed meanwhile
        assertEquals(List.of(), clicks);
    }

    @Test
    void serverEntitiesAreCheckedByTheServer() {
        clickFrom(hologram(HologramType.DISPLAY), new Location(world, 40, 64, 0), 0);
        assertEquals(List.of(0), clicks);
    }
}
