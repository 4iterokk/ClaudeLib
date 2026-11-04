package dev.claudelib.api.menu;

/**
 * Why a {@link MenuSession} ended.
 *
 * <pre>{@code if (event.reason() == CloseReason.PLAYER) { ... } }</pre>
 */
public enum CloseReason {
    /** Player closed the inventory (or an action/API call closed it). Runs {@code close_commands}. */
    PLAYER,
    /** Another menu replaced this one. {@code close_commands} do not run. */
    SWITCH,
    /** Menu reloaded. */
    RELOAD,
    /** Player left the server. */
    QUIT,
    /** ClaudeLib or the owning plugin was disabled. */
    DISABLE
}
