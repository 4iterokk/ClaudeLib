package dev.claudelib.core.hologram;

import dev.claudelib.api.action.ActionScript;
import dev.claudelib.api.hologram.Hologram;
import dev.claudelib.api.hologram.HologramClickHandler;
import dev.claudelib.api.hologram.HologramDefinition;
import dev.claudelib.api.hologram.HologramLine;
import dev.claudelib.api.hologram.HologramSettings;
import dev.claudelib.api.hologram.HologramType;
import dev.claudelib.core.text.Colors;
import dev.claudelib.core.text.TextPipeline;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Shared state and logic of all hologram backends. Main thread only. */
public abstract class BaseHologram implements Hologram {

    private static final double DEFAULT_REACH = 3;
    /** Same tolerance for movement and latency as the vanilla server. */
    private static final double REACH_BUFFER = 3;

    protected final HologramServiceImpl service;
    private final Plugin owner;
    private final String id;
    private final HologramType type;
    protected final HologramSettings settings;
    protected Location location;
    protected List<HologramLine> lines;
    private final Optional<HologramClickHandler> onClick;
    private final ActionScript script;
    private final Set<UUID> shown = new HashSet<>();
    private final Set<UUID> hidden = new HashSet<>();
    private boolean alive = true;

    protected BaseHologram(HologramServiceImpl service, HologramDefinition def, ActionScript script) {
        this.service = service;
        this.owner = def.owner();
        this.id = def.id();
        this.type = def.type();
        this.settings = def.settings();
        this.location = def.location();
        this.lines = new ArrayList<>(def.lines());
        this.onClick = def.onClick();
        this.script = script;
    }

    // ---- backend hooks ---------------------------------------------------------------------

    /** Creates everything for the current lines/location. */
    protected abstract void spawn();

    /** Removes everything. */
    protected abstract void despawn();

    /** Line {@code index} changed but the line structure (count and kinds) did not. */
    protected abstract void updateLine(int index);

    /** Visibility of {@code player} may have changed. */
    protected abstract void applyVisibility(Player player);

    /** Called every tick by the service. */
    protected void tick(int now) {
        if (settings.updateInterval() > 0 && now % settings.updateInterval() == 0) {
            autoRefresh();
        }
    }

    /**
     * Timed refresh from {@code updateInterval}. Shared-entity backends refresh for everyone, but only while a
     * player is within {@code updateRange}; {@code PACKET} overrides this to refresh only viewers in range.
     */
    protected void autoRefresh() {
        if (settings.updateRange() == 0 || location.getWorld().getPlayers().stream().anyMatch(this::inUpdateRange)) {
            refresh();
        }
    }

    /** Whether timed refreshes reach {@code player} ({@code updateRange} 0 = always). */
    protected boolean inUpdateRange(Player player) {
        int range = settings.updateRange();
        if (range == 0) {
            return true;
        }
        Location at = player.getLocation();
        return at.getWorld() == location.getWorld() && at.distanceSquared(location) <= (double) range * range;
    }

    /** A player joined the server. */
    protected void onJoin(Player player) {
    }

    /** A player left, changed world or respawned: client-side state is gone. */
    protected void forget(Player player) {
    }

    // ---- layout ----------------------------------------------------------------------------

    /** Size multiplier of the backend (1 for armor stands). */
    protected float scale() {
        return settings.scale();
    }

    /** Vertical space line {@code i} takes. */
    protected double height(int i) {
        HologramLine line = lines.get(i);
        double h = line.height() > 0 ? line.height()
                : line instanceof HologramLine.Item ? settings.itemLineHeight() : settings.lineSpacing();
        return h * scale();
    }

    /** Y offsets (negative, relative to {@link #location}) of the bottom of every line. */
    protected double[] bottoms() {
        double[] out = new double[lines.size()];
        double y = 0;
        for (int i = 0; i < out.length; i++) {
            y -= height(i);
            out[i] = y;
        }
        return out;
    }

    // ---- text ------------------------------------------------------------------------------

    /** Whether a text needs per-viewer or time-based resolution. */
    protected static boolean dynamic(String raw) {
        return raw.indexOf('%') >= 0 || raw.indexOf('{') >= 0;
    }

    /** Renders a text line; {@code viewer == null} = global (PlaceholderAPI without a player). */
    protected Component render(String raw, Player viewer) {
        if (raw.isEmpty()) {
            return Component.empty();
        }
        String source = TextPipeline.toSource(raw, settings.textFormat());
        source = service.core().text().resolveViewer(source, viewer, TextPipeline.Escape.MINIMESSAGE);
        return Colors.parseMiniMessage(source);
    }

    // ---- clicks ----------------------------------------------------------------------------

    Optional<HologramClickHandler> clickHandler() {
        return onClick;
    }

    ActionScript script() {
        return script;
    }

    protected boolean clickable() {
        return onClick.isPresent() || script != null;
    }

    /**
     * Whether {@code player} could really have clicked line {@code line}. The server checks the distance for its own
     * entities; client-side ones have only the client's word, so {@code PACKET} is checked here like vanilla does.
     */
    protected boolean canClick(Player player, int line) {
        if (type != HologramType.PACKET) {
            return true;
        }
        if (line >= lines.size() || player.getWorld() != location.getWorld()) {
            return false;
        }
        double bottom = location.getY() + bottoms()[line];
        double half = settings.clickWidth() / 2;
        Location eye = player.getEyeLocation();
        double dx = Math.max(0, Math.abs(eye.getX() - location.getX()) - half);
        double dz = Math.max(0, Math.abs(eye.getZ() - location.getZ()) - half);
        double dy = Math.max(0, Math.max(bottom - eye.getY(), eye.getY() - bottom - height(line)));
        AttributeInstance range = player.getAttribute(Attribute.ENTITY_INTERACTION_RANGE);
        double reach = (range == null ? DEFAULT_REACH : range.getValue()) + REACH_BUFFER;
        return dx * dx + dy * dy + dz * dz <= reach * reach;
    }

    // ---- Hologram --------------------------------------------------------------------------

    @Override
    public String id() {
        return id;
    }

    @Override
    public Plugin owner() {
        return owner;
    }

    @Override
    public HologramType type() {
        return type;
    }

    @Override
    public HologramSettings settings() {
        return settings;
    }

    @Override
    public Location location() {
        return location.clone();
    }

    @Override
    public List<HologramLine> lines() {
        return List.copyOf(lines);
    }

    @Override
    public void setLines(List<HologramLine> newLines) {
        List<HologramLine> copy = List.copyOf(newLines);
        if (!alive) {
            lines = new ArrayList<>(copy);
            return;
        }
        boolean sameStructure = copy.size() == lines.size();
        for (int i = 0; sameStructure && i < copy.size(); i++) {
            // A different height moves the lines below it, so it needs a respawn like a different kind.
            sameStructure = copy.get(i).getClass() == lines.get(i).getClass()
                    && copy.get(i).height() == lines.get(i).height();
        }
        List<HologramLine> old = lines;
        lines = new ArrayList<>(copy);
        if (sameStructure) {
            for (int i = 0; i < copy.size(); i++) {
                if (!copy.get(i).equals(old.get(i))) {
                    updateLine(i);
                }
            }
        } else {
            despawn();
            spawn();
        }
    }

    @Override
    public void setLine(int index, HologramLine line) {
        Objects.requireNonNull(line, "line");
        List<HologramLine> copy = new ArrayList<>(lines);
        copy.set(index, line);
        setLines(copy);
    }

    @Override
    public void addLine(HologramLine line) {
        List<HologramLine> copy = new ArrayList<>(lines);
        copy.add(Objects.requireNonNull(line, "line"));
        setLines(copy);
    }

    @Override
    public void removeLine(int index) {
        List<HologramLine> copy = new ArrayList<>(lines);
        copy.remove(index);
        setLines(copy);
    }

    @Override
    public void teleport(Location target) {
        if (target == null || target.getWorld() == null) {
            throw new IllegalArgumentException("Location needs a world");
        }
        location = target.clone();
        if (alive) {
            despawn();
            spawn();
        }
    }

    @Override
    public void refresh() {
        if (!alive) {
            return;
        }
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i) instanceof HologramLine.Text t && dynamic(t.text())) {
                updateLine(i);
            }
        }
    }

    @Override
    public void show(Player player) {
        hidden.remove(player.getUniqueId());
        if (!settings.visibleByDefault()) {
            shown.add(player.getUniqueId());
        }
        if (alive) {
            applyVisibility(player);
        }
    }

    @Override
    public void hide(Player player) {
        shown.remove(player.getUniqueId());
        if (settings.visibleByDefault()) {
            hidden.add(player.getUniqueId());
        }
        if (alive) {
            applyVisibility(player);
        }
    }

    @Override
    public boolean canSee(Player player) {
        UUID uuid = player.getUniqueId();
        return settings.visibleByDefault() ? !hidden.contains(uuid) : shown.contains(uuid);
    }

    @Override
    public boolean isSpawned() {
        return alive;
    }

    @Override
    public void delete() {
        service.remove(this);
    }

    /** Called by the service when the hologram is removed. */
    void kill() {
        if (alive) {
            alive = false;
            despawn();
        }
    }

    @Override
    public String toString() {
        return "Hologram[" + owner.getName() + ":" + id + ", " + type + ", " + lines.size() + " lines]";
    }
}
