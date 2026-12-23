package dev.claudelib.core.listener;

import dev.claudelib.api.event.MenuClickEvent;
import dev.claudelib.api.item.PageEntry;
import dev.claudelib.api.menu.ClickHandler;
import dev.claudelib.api.menu.ClickKind;
import dev.claudelib.api.menu.CloseReason;
import dev.claudelib.api.menu.MenuItemDefinition;
import dev.claudelib.core.Core;
import dev.claudelib.core.Ctx;
import dev.claudelib.core.menu.ClaudeMenuHolder;
import dev.claudelib.core.menu.Holders;
import dev.claudelib.core.menu.MenuSessionImpl;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;

/**
 * Click/drag/close handling. Every click or drag while a ClaudeLib menu is the top inventory is
 * cancelled — including clicks in the player's own inventory (shift-click, double-click collect,
 * number keys, offhand swap, drops).
 */
public final class MenuListener implements Listener {

    private final Core core;
    private final Map<UUID, Integer> lastClick = new HashMap<>();

    public MenuListener(Core core) {
        this.core = core;
    }

    static ClaudeMenuHolder holder(Inventory inventory) {
        return Holders.menu(inventory);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent event) {
        ClaudeMenuHolder holder = holder(event.getView().getTopInventory());
        if (holder == null) {
            return;
        }
        // Safety first: nothing ever moves in or out of a menu.
        event.setCancelled(true);
        event.setResult(Event.Result.DENY);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        MenuSessionImpl session = holder.session();
        Inventory top = event.getView().getTopInventory();
        int raw = event.getRawSlot();
        if (session.isClosed() || raw < 0 || raw >= top.getSize() || event.getClickedInventory() != top) {
            return;
        }
        if (event.getClick() == ClickType.DOUBLE_CLICK) {
            return; // the preceding single click already fired
        }
        int now = Bukkit.getCurrentTick();
        int cooldown = core.config().clickCooldownTicks();
        Integer last = lastClick.get(player.getUniqueId());
        if (cooldown > 0 && last != null && now - last < cooldown) {
            return;
        }
        lastClick.put(player.getUniqueId(), now);

        if (session.isAnimating() && session.menu().animation().map(a -> a.skipOnClick()).orElse(false)) {
            core.guard().enter();
            try {
                session.skipAnimation(); // the click only finishes the animation
            } finally {
                core.guard().exit();
            }
            return;
        }

        core.guard().enter();
        try {
            dispatch(session, raw, event.getClick());
        } finally {
            core.guard().exit();
        }
    }

    private void dispatch(MenuSessionImpl session, int slot, ClickType type) {
        if (session.isStale(slot)) {
            session.refresh(); // show the current state instead of running an outdated item
            return;
        }
        Optional<MenuItemDefinition> item = session.itemAt(slot);
        Optional<PageEntry> entry = session.entryAt(slot);
        MenuClickEvent api = new MenuClickEvent(session, slot, type, session.itemKeyAt(slot).orElse(null));
        Bukkit.getPluginManager().callEvent(api);
        if (api.isCancelled() || (item.isEmpty() && entry.isEmpty())) {
            return;
        }
        ClickKind kind = ClickKind.of(type).orElse(null);
        Ctx ctx = Ctx.of(core, session).withClick(kind, slot);
        if (entry.isPresent()) {
            ctx = ctx.withEntry(entry.get());
        }
        if (item.isPresent()) {
            MenuItemDefinition def = item.get();
            if (!core.evaluator().test(def.clickRequirement(), ctx, true)) {
                return;
            }
            ClickHandler specific = kind == null ? null : def.handlers().get(kind);
            if (specific != null && !core.evaluator().test(specific.requirement(), ctx, true)) {
                return;
            }
            Optional<ClickHandler> handler = def.handlerFor(kind);
            if (handler.isPresent()) {
                if (!core.actions().runAll(handler.get().actions(), ctx)) {
                    return;
                }
            }
        }
        if (entry.isPresent() && entry.get().onClick().isPresent() && !session.isClosed()) {
            core.actions().run(entry.get().onClick().get(), ctx);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        if (holder(event.getView().getTopInventory()) != null) {
            event.setCancelled(true);
            event.setResult(Event.Result.DENY);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onMove(InventoryMoveItemEvent event) {
        if (holder(event.getSource()) != null || holder(event.getDestination()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        ClaudeMenuHolder holder = holder(event.getInventory());
        if (holder == null) {
            return;
        }
        MenuSessionImpl session = holder.session();
        if (session.isClosed() || session.inventory() != event.getInventory()) {
            return; // title reopen: the session moved to a new inventory
        }
        core.menus().endSession(session, session.switching() ? CloseReason.SWITCH : CloseReason.PLAYER);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player p = event.getPlayer();
        lastClick.remove(p.getUniqueId());
        core.cooldowns().clear(p.getUniqueId());
        core.displays().forget(p);
        core.menus().sessionImpl(p).ifPresent(s -> core.menus().endSession(s, CloseReason.QUIT));
    }
}
