# ClaudeLib

One standard menu (GUI) format for Paper **1.21.4+** plugins — DeluxeMenus-style YAML **or** a
fluent Java API, both producing the same immutable menu definition.

```yaml
menu_title: "<gold>Kits <gray>({page}/{max_page})"
rows: 6
open_command: kits
pagination: { slots: "10-16,19-25,28-34", source: claudeduels:kits }
items:
  close:
    material: BARRIER
    slot: 49
    display_name: "<red>Close"
    click_commands: ["[close]"]
```

- **Safe by default** — every click and drag in a menu is cancelled (including shift-click,
  number keys, offhand swap, double-click collect), menu items carry a PDC marker and are purged if
  they ever leak, inventory changes from click handlers are deferred a tick.
- **Complete** — requirements, 17 built-in actions with delay/chance modifiers, MiniMessage + legacy,
  PlaceholderAPI, pagination, live updates, `[back]` history, dynamic open commands, Vault.
- **Extensible** — register your own actions, requirement types, placeholders and pagination sources.
- **Agent-friendly** — [AGENT_GUIDE.md](docs/AGENT_GUIDE.md), JSON Schema, precise
  `file:line path: message (hint)` errors, `/claudelib validate` and `/claudelib dump-registry`.

## Actions

Used in `click_commands`, `left_click_commands` / `right_click_commands` / …, `open_commands`,
`close_commands`, and `success_commands` / `deny_commands` of requirements. Format:
`"<modifiers> [type] arguments"`.

| Action | Usage | Effect |
|---|---|---|
| `[player]` | `[player] spawn` | Run a command as the player (no leading `/`) |
| `[console]` | `[console] give {player} diamond 1` | Run a command as console |
| `[op]` | `[op] fly` | Run as the player with temporary op — **disabled by default** (`allow-op-action`) |
| `[message]` | `[message] <green>Hello {player}` | Chat message to the player |
| `[broadcast]` | `[broadcast] <gold>{player} opened kits` | Chat message to everyone |
| `[actionbar]` | `[actionbar] <red>Cooldown` | Action bar message |
| `[title]` | `[title] <gold>Title;<gray>Subtitle;10;40;10` | Title; subtitle; fadeIn; stay; fadeOut (ticks) |
| `[sound]` | `[sound] minecraft:entity.player.levelup 1 1` | Play a sound: key [volume] [pitch] |
| `[open]` | `[open] stats {player}` | Open a menu (`id` or `plugin:id`) with args |
| `[back]` | `[back]` | Reopen the previous menu from history |
| `[close]` | `[close]` | Close the menu |
| `[refresh]` | `[refresh]` | Re-render the menu |
| `[page]` | `[page] next` | Pagination: `next`, `prev`, `first`, `last` or a number |
| `[connect]` | `[connect] lobby` | BungeeCord/Velocity server switch |
| `[give_money]` | `[give_money] 100` | Deposit money (Vault) |
| `[take_money]` | `[take_money] 100` | Withdraw money (Vault) |
| `[set_state]` | `[set_state] tab=2` | Session variable, read as `{state:tab}`; empty value removes it |

**Modifiers** (before the type, combinable): `<delay=20>` runs N ticks later, `<chance=50>` runs
with N % probability — e.g. `"<delay=40> <chance=10> [message] <gold>Lucky!"`.

**Custom actions** registered by other plugins are namespaced: `[claudeduels:queue] ranked`.
Run `/claudelib dump-registry` to list every registered action. Full reference: [ACTIONS.md](docs/ACTIONS.md).

## Modules

| Module | Purpose |
|---|---|
| `claudelib-api` | Public API — depend on it with `compileOnly` |
| `claudelib-core` | The plugin (`ClaudeLib.jar`) |
| `claudelib-example` | Example plugin; every doc snippet is compiled from it |

## Build

```bash
./gradlew build
```

The plugin jar is `claudelib-core/build/libs/ClaudeLib-<version>.jar`. `./gradlew :claudelib-core:runServer`
starts a Paper 1.21.4 test server with ClaudeLib and the example plugin.

## Docs

[Agent guide](docs/AGENT_GUIDE.md) · [Syntax](docs/SYNTAX.md) · [Actions](docs/ACTIONS.md) ·
[Requirements](docs/REQUIREMENTS.md) · [Recipes](docs/RECIPES.md) · [Schema](schema/menu.schema.json)
