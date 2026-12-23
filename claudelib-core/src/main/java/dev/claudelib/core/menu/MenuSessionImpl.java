package dev.claudelib.core.menu;

import dev.claudelib.api.item.ItemSource;
import dev.claudelib.api.item.ItemTemplate;
import dev.claudelib.api.item.PageEntry;
import dev.claudelib.api.menu.CloseReason;
import dev.claudelib.api.menu.MenuContext;
import dev.claudelib.api.menu.MenuDefinition;
import dev.claudelib.api.menu.MenuId;
import dev.claudelib.api.menu.MenuItemDefinition;
import dev.claudelib.api.menu.MenuSession;
import dev.claudelib.api.menu.PaginationSettings;
import dev.claudelib.core.Core;
import dev.claudelib.core.Ctx;
import dev.claudelib.core.text.TextPipeline;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

/** Live menu of one player. Main thread only. */
public final class MenuSessionImpl implements MenuSession {

    /** Snapshot used by {@code [back]}. */
    public record HistoryEntry(MenuDefinition menu, MenuContext context, int page, Map<String, String> states) {
    }

    private final Core core;
    private final Player player;
    private final MenuDefinition menu;
    private final MenuContext context;
    private final List<HistoryEntry> history;
    private final Map<String, String> states = new LinkedHashMap<>();
    private final List<List<MenuItemDefinition>> candidates;
    private final Map<Integer, Integer> paginationIndex = new HashMap<>();

    private ClaudeMenuHolder holder;
    private Inventory inventory;
    private String renderedTitle;
    private int page = 1;
    private int maxPage = 1;
    private List<PageEntry> entries = List.of();
    private final MenuItemDefinition[] slotItems;
    private final PageEntry[] slotEntries;
    private BukkitTask updateTask;
    private final AnimationEngine.Playback playback;
    private boolean closed;
    private boolean switching;

    MenuSessionImpl(Core core, Player player, MenuDefinition menu, MenuContext context, List<HistoryEntry> history) {
        this.core = core;
        this.player = player;
        this.menu = menu;
        this.context = context;
        this.history = new ArrayList<>(history);
        this.slotItems = new MenuItemDefinition[menu.size()];
        this.slotEntries = new PageEntry[menu.size()];
        this.candidates = buildCandidates(menu);
        this.playback = core.animations().prepare(menu.animation(), menu.size()).orElse(null);
        menu.pagination().ifPresent(p -> {
            for (int i = 0; i < p.slots().size(); i++) {
                paginationIndex.put(p.slots().get(i), i);
            }
        });
    }

    /** Per slot: items sorted by priority (lower first); equal priority → later declaration first. */
    private static List<List<MenuItemDefinition>> buildCandidates(MenuDefinition menu) {
        List<List<MenuItemDefinition>> out = new ArrayList<>(menu.size());
        for (int i = 0; i < menu.size(); i++) {
            out.add(new ArrayList<>());
        }
        List<MenuItemDefinition> items = menu.items();
        for (int index = 0; index < items.size(); index++) {
            for (int slot : items.get(index).slots()) {
                if (slot >= 0 && slot < menu.size()) {
                    out.get(slot).add(items.get(index));
                }
            }
        }
        for (List<MenuItemDefinition> list : out) {
            if (list.size() > 1) {
                Map<MenuItemDefinition, Integer> order = new HashMap<>();
                for (int i = 0; i < items.size(); i++) {
                    order.put(items.get(i), i);
                }
                list.sort(Comparator.comparingInt(MenuItemDefinition::priority)
                        .thenComparing(Comparator.comparingInt((MenuItemDefinition d) -> order.get(d)).reversed()));
            }
        }
        return out;
    }

    // ---- lifecycle (called by MenuServiceImpl) ---------------------------------------------

    /** Creates the inventory and renders everything. */
    void create() {
        Ctx ctx = Ctx.of(core, this);
        Component title = core.text().parse(menu.title(), ctx, ctx.format());
        renderedTitle = TextPipeline.MM.serialize(title);
        holder = new ClaudeMenuHolder(this);
        inventory = menu.inventoryType() == InventoryType.CHEST
                ? Bukkit.createInventory(holder, menu.size(), title)
                : Bukkit.createInventory(holder, menu.inventoryType(), title);
        holder.inventory(inventory);
        renderAll(ctx);
    }

    void startUpdates() {
        if (menu.updateInterval() > 0 && updateTask == null) {
            updateTask = Bukkit.getScheduler().runTaskTimer(core.plugin(), this::updateTick,
                    menu.updateInterval(), menu.updateInterval());
        }
    }

    /** Starts the opening animation (no-op for menus without {@code animation:}). */
    void startAnimation() {
        if (playback != null) {
            core.animations().start(this);
        }
    }

    /** @return animation progress, {@code null} when the menu has no animation */
    AnimationEngine.Playback playback() {
        return playback;
    }

    /** Called by {@link AnimationEngine} when slots appear. */
    void reveal(List<Integer> slots) {
        if (closed || inventory == null || slots.isEmpty()) {
            return;
        }
        Ctx ctx = Ctx.of(core, this);
        for (int slot : slots) {
            if (slot >= 0 && slot < menu.size()) {
                renderSlot(slot, ctx);
            }
        }
    }

    void restore(HistoryEntry entry) {
        this.page = Math.max(1, entry.page());
        this.states.putAll(entry.states());
    }

    HistoryEntry snapshot() {
        return new HistoryEntry(menu, context, page, Map.copyOf(states));
    }

    List<HistoryEntry> historyEntries() {
        return Collections.unmodifiableList(history);
    }

    void markSwitching() {
        switching = true;
    }

    public boolean switching() {
        return switching;
    }

    /** Ends the session (idempotent). Close actions run only for {@link CloseReason#PLAYER}. */
    boolean end() {
        if (closed) {
            return false;
        }
        closed = true;
        if (updateTask != null) {
            updateTask.cancel();
            updateTask = null;
        }
        if (playback != null) {
            core.animations().stop(this);
        }
        return true;
    }

    // ---- rendering -------------------------------------------------------------------------

    private void renderAll(Ctx ctx) {
        loadEntries(ctx);
        for (int slot = 0; slot < menu.size(); slot++) {
            renderSlot(slot, ctx);
        }
    }

    private void loadEntries(Ctx ctx) {
        Optional<PaginationSettings> pagination = menu.pagination();
        if (pagination.isEmpty()) {
            entries = List.of();
            maxPage = 1;
            page = 1;
            return;
        }
        PaginationSettings p = pagination.get();
        Optional<ItemSource> source = p.inlineSource().or(() -> p.sourceKey().flatMap(k -> core.sources().source(k)));
        List<PageEntry> list = List.of();
        if (source.isEmpty()) {
            core.plugin().getLogger().warning("Menu " + menu.id() + ": item source "
                    + p.sourceKey().orElse("?") + " is not registered");
        } else {
            try {
                List<PageEntry> got = source.get().entries(ctx);
                list = got == null ? List.of() : List.copyOf(got);
            } catch (RuntimeException e) {
                core.plugin().getLogger().log(Level.WARNING, "Item source of menu " + menu.id() + " failed", e);
            }
        }
        entries = list;
        int perPage = p.slots().size();
        maxPage = Math.max(1, (entries.size() + perPage - 1) / perPage);
        page = Math.max(1, Math.min(page, maxPage));
    }

    private void renderSlot(int slot, Ctx ctx) {
        slotItems[slot] = null;
        slotEntries[slot] = null;
        ItemStack stack = null;
        if (playback != null && playback.hidden(slot)) {
            // Not shown yet: placeholder (or nothing), never clickable.
            ItemStack placeholder = playback.animation().placeholder()
                    .map(t -> safeRender(() -> core.renderer().render(t, ctx), "animation placeholder"))
                    .orElse(null);
            inventory.setItem(slot, placeholder);
            return;
        }
        Integer pIndex = paginationIndex.get(slot);
        boolean handled = false;
        if (pIndex != null) {
            PaginationSettings p = menu.pagination().orElseThrow();
            int entryIndex = (page - 1) * p.slots().size() + pIndex;
            if (entryIndex < entries.size()) {
                PageEntry entry = entries.get(entryIndex);
                slotEntries[slot] = entry;
                slotItems[slot] = p.entryTemplate().orElse(null);
                stack = safeRender(() -> core.renderer().renderEntry(entry,
                        p.entryTemplate().map(MenuItemDefinition::item), ctx), "entry " + entryIndex);
                handled = true;
            } else if (p.emptyItem().isPresent()) {
                ItemTemplate empty = p.emptyItem().get();
                stack = safeRender(() -> core.renderer().render(empty, ctx), "empty_item");
                handled = true;
            }
        }
        if (!handled) {
            MenuItemDefinition item = visibleItem(slot, ctx);
            if (item != null) {
                slotItems[slot] = item;
                stack = safeRender(() -> core.renderer().render(item.item(), ctx), "item " + item.key());
            }
        }
        inventory.setItem(slot, stack);
    }

    /** The item whose view requirement passes right now, or null. */
    private MenuItemDefinition visibleItem(int slot, Ctx ctx) {
        for (MenuItemDefinition item : candidates.get(slot)) {
            if (core.evaluator().test(item.viewRequirement(), ctx, false)) {
                return item;
            }
        }
        return null;
    }

    /**
     * Whether the slot no longer shows what it should: conditions may have changed since it was rendered.
     * Pagination entries have no view requirement and are never stale.
     */
    public boolean isStale(int slot) {
        return slotItems[slot] != null && slotEntries[slot] == null
                && visibleItem(slot, Ctx.of(core, this)) != slotItems[slot];
    }

    private ItemStack safeRender(java.util.function.Supplier<ItemStack> render, String what) {
        try {
            return render.get();
        } catch (RuntimeException e) {
            core.plugin().getLogger().log(Level.WARNING, "Rendering " + what + " of menu " + menu.id() + " failed", e);
            return null;
        }
    }

    private void updateTick() {
        if (closed || !player.isOnline()) {
            return;
        }
        Ctx ctx = Ctx.of(core, this);
        for (int slot = 0; slot < menu.size(); slot++) {
            if (playback != null && playback.hidden(slot)) {
                continue;
            }
            boolean dynamic = false;
            if (slotEntries[slot] != null) {
                dynamic = slotItems[slot] != null && slotItems[slot].update();
            } else {
                for (MenuItemDefinition item : candidates.get(slot)) {
                    if (item.update()) {
                        dynamic = true;
                        break;
                    }
                }
            }
            if (dynamic) {
                renderSlot(slot, ctx);
            }
        }
    }

    // ---- MenuSession -----------------------------------------------------------------------

    @Override
    public Player player() {
        return player;
    }

    @Override
    public MenuDefinition menu() {
        return menu;
    }

    @Override
    public MenuContext context() {
        return context;
    }

    @Override
    public Inventory inventory() {
        return inventory;
    }

    public ClaudeMenuHolder holder() {
        return holder;
    }

    @Override
    public int page() {
        return page;
    }

    @Override
    public int maxPage() {
        return maxPage;
    }

    @Override
    public void setPage(int newPage) {
        int clamped = Math.max(1, Math.min(newPage, maxPage));
        if (clamped != page) {
            page = clamped;
            refresh();
        }
    }

    @Override
    public boolean nextPage() {
        if (page < maxPage) {
            setPage(page + 1);
            return true;
        }
        return false;
    }

    @Override
    public boolean previousPage() {
        if (page > 1) {
            setPage(page - 1);
            return true;
        }
        return false;
    }

    @Override
    public Optional<String> state(String key) {
        return Optional.ofNullable(states.get(key));
    }

    @Override
    public void setState(String key, String value) {
        if (value == null) {
            states.remove(key);
        } else {
            states.put(key, value);
        }
    }

    @Override
    public Map<String, String> states() {
        return Collections.unmodifiableMap(states);
    }

    @Override
    public void refresh() {
        if (closed) {
            return;
        }
        Ctx ctx = Ctx.of(core, this);
        renderAll(ctx);
        Component title = core.text().parse(menu.title(), ctx, ctx.format());
        String serialized = TextPipeline.MM.serialize(title);
        if (!serialized.equals(renderedTitle)) {
            core.menus().runSafely(() -> reopenWithTitle());
        }
    }

    /** Re-creates the inventory with a new title (only way to change a title without NMS). */
    private void reopenWithTitle() {
        if (closed || !player.isOnline()) {
            return;
        }
        Inventory old = inventory;
        create();
        if (inventory != old) {
            player.openInventory(inventory);
        }
    }

    @Override
    public void close() {
        if (!closed) {
            core.menus().runSafely(() -> {
                if (!closed && Holders.of(player.getOpenInventory().getTopInventory()) == holder) {
                    player.closeInventory();
                }
                // If the close event did not end the session (e.g. inventory already gone), end it now.
                core.menus().endSession(this, CloseReason.PLAYER);
            });
        }
    }

    @Override
    public boolean isAnimating() {
        return playback != null && !playback.finished() && !closed;
    }

    @Override
    public void skipAnimation() {
        if (isAnimating()) {
            core.animations().skip(this);
        }
    }

    @Override
    public boolean isOpen() {
        return !closed;
    }

    @Override
    public List<MenuId> history() {
        return history.stream().map(h -> h.menu().id()).toList();
    }

    @Override
    public Optional<String> itemKeyAt(int slot) {
        if (slot < 0 || slot >= slotItems.length || slotEntries[slot] != null || slotItems[slot] == null) {
            return Optional.empty();
        }
        return Optional.of(slotItems[slot].key());
    }

    /** Item definition shown in a slot (entry template for pagination entries). */
    public Optional<MenuItemDefinition> itemAt(int slot) {
        return slot < 0 || slot >= slotItems.length ? Optional.empty() : Optional.ofNullable(slotItems[slot]);
    }

    public Optional<PageEntry> entryAt(int slot) {
        return slot < 0 || slot >= slotEntries.length ? Optional.empty() : Optional.ofNullable(slotEntries[slot]);
    }

    public boolean isClosed() {
        return closed;
    }
}
