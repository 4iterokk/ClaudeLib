package dev.claudelib.core.menu;

/**
 * Tracks whether we are inside an inventory click/close event. Opening or closing inventories
 * from inside those events is deferred to the next tick (avoids Bukkit inventory state bugs).
 * Main thread only.
 */
public final class ClickGuard {

    private int depth;

    public void enter() {
        depth++;
    }

    public void exit() {
        depth = Math.max(0, depth - 1);
    }

    public boolean active() {
        return depth > 0;
    }
}
