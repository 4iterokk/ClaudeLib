# ClaudeLib actions

An action line is `"<modifiers> [type] arguments"`. Lines appear in `open_commands`,
`close_commands`, `*_click_commands`, requirement `success_commands` / `deny_commands`, and in Java
via `ClickAction.of("...")`, `MenuItem.Builder#actions(...)` or `ActionContext#run(...)`.

## Modifiers

| Modifier | Effect |
|---|---|
| `<delay=20>` | Run 20 ticks later (skipped if the player left). |
| `<chance=50>` | Run with 50 % probability (0..100). |

`"<delay=40> <chance=10> [message] <gold>Lucky!"` — modifiers can be combined, before the `[type]`.

## Argument handling

Placeholders in the arguments are resolved for the clicking player. Text actions (`message`,
`broadcast`, `actionbar`, `title`) escape player-controlled values before MiniMessage parsing.
Command-like actions sanitise every substituted value: `;`, newlines and a leading `/` are removed,
so `{arg:x}` can never chain or add commands.

## Built-in actions

| Action | Arguments | Notes |
|---|---|---|
| `[player]` | command without `/` | Runs as the player: `[player] spawn` |
| `[console]` | command | Runs as console: `[console] give {player} diamond 1` |
| `[op]` | command | Runs as the player with temporary op. **Disabled** unless `allow-op-action: true`. |
| `[message]` | text | Chat message to the player. |
| `[broadcast]` | text | Chat message to everyone (placeholders resolved for the clicker). |
| `[actionbar]` | text | Action bar message. |
| `[title]` | `title;subtitle;fadeIn;stay;fadeOut` | Times in ticks, defaults 10/40/10. |
| `[sound]` | `key [volume] [pitch]` | `[sound] minecraft:entity.player.levelup 1 1` (`minecraft:` optional) |
| `[open]` | `menu [args...]` | Same plugin: `[open] stats {player}`; other plugin: `[open] shop:main`. Args map onto the target's `args:`. |
| `[back]` | — | Reopen the previous menu (page and state restored). Closes if there is no history. |
| `[close]` | — | Close the menu (runs `close_commands`). |
| `[refresh]` | — | Re-render all items (and title). |
| `[page]` | `next`, `prev`, `first`, `last`, `<n>` | Pagination. |
| `[connect]` | server | BungeeCord/Velocity `Connect` plugin message. |
| `[give_money]` | amount | Vault deposit (needs Vault + an economy plugin). |
| `[take_money]` | amount | Vault withdraw. Pair with a `has money` requirement. |
| `[set_state]` | `key=value` | Session variable, read with `{state:key}`. Empty value removes it. Follow with `[refresh]` to show changes. |

## Custom actions

Plugins register actions under their namespace:

```yaml
click_commands:
  - "[claudeexample:heal] 10"     # handler gets ctx.argument() == "10"
```

See the Java snippet in [AGENT_GUIDE.md](AGENT_GUIDE.md#recipe-4--custom-action-requirement-placeholder).
`/claudelib dump-registry` lists every registered action with its owner and usage.
