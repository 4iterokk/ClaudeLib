package dev.claudelib.core.hologram.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.event.PacketListener;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import dev.claudelib.api.action.ActionScript;
import dev.claudelib.api.hologram.HologramDefinition;
import dev.claudelib.core.hologram.BaseHologram;
import dev.claudelib.core.hologram.HologramServiceImpl;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Everything that touches packetevents. Only instantiated when the packetevents plugin is present,
 * so ClaudeLib works without it.
 */
public final class PacketBridge {

    private final HologramServiceImpl service;
    /** Client-side entity ids, counting down from the top so they never meet server ids. */
    private final AtomicInteger ids = new AtomicInteger(Integer.MAX_VALUE);
    private final Map<Integer, HologramServiceImpl.Target> targets = new ConcurrentHashMap<>();
    private PacketListenerCommon listener;

    public PacketBridge(HologramServiceImpl service) {
        this.service = service;
    }

    public BaseHologram create(HologramServiceImpl svc, HologramDefinition def, ActionScript script) {
        return new PacketHologram(this, svc, def, script);
    }

    /** Whether packets can be sent; registers the click listener on first success. */
    boolean ready() {
        PacketEventsAPI<?> api = PacketEvents.getAPI();
        if (api == null || !api.isInitialized()) {
            return false;
        }
        if (listener == null) {
            listener = api.getEventManager().registerListener(new ClickListener(), PacketListenerPriority.NORMAL);
        }
        return true;
    }

    public void tick() {
        ready();
    }

    int nextId() {
        return ids.getAndDecrement();
    }

    void target(int entityId, BaseHologram hologram, int line) {
        targets.put(entityId, new HologramServiceImpl.Target(hologram, line));
    }

    void untarget(int entityId) {
        targets.remove(entityId);
    }

    void send(Player player, PacketWrapper<?> packet) {
        PacketEvents.getAPI().getPlayerManager().sendPacket(player, packet);
    }

    public void shutdown() {
        PacketEventsAPI<?> api = PacketEvents.getAPI();
        if (listener != null && api != null) {
            api.getEventManager().unregisterListener(listener);
        }
        listener = null;
        targets.clear();
    }

    /** Clicks on client-side entities; runs on netty threads, hands over to the main thread. */
    private final class ClickListener implements PacketListener {
        @Override
        public void onPacketReceive(PacketReceiveEvent event) {
            if (event.getPacketType() != PacketType.Play.Client.INTERACT_ENTITY) {
                return;
            }
            WrapperPlayClientInteractEntity packet = new WrapperPlayClientInteractEntity(event);
            HologramServiceImpl.Target target = targets.get(packet.getEntityId());
            if (target == null) {
                return;
            }
            event.setCancelled(true);
            WrapperPlayClientInteractEntity.InteractAction action = packet.getAction();
            if (action == WrapperPlayClientInteractEntity.InteractAction.INTERACT_AT
                    || action == WrapperPlayClientInteractEntity.InteractAction.INTERACT
                    && packet.getHand() != InteractionHand.MAIN_HAND) {
                return;
            }
            Player player = event.getPlayer();
            Plugin plugin = service.core().plugin();
            if (player == null || !plugin.isEnabled()) {
                return;
            }
            boolean left = action == WrapperPlayClientInteractEntity.InteractAction.ATTACK;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    service.click(player, target, left);
                }
            });
        }
    }
}
