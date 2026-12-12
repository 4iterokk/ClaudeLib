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
- **Complete** — requirements, 22 built-in actions (boss bars, titles, sounds, effects...) with flags and delay/chance modifiers, MiniMessage + legacy + hex colours (mixed, cached),
  PlaceholderAPI, pagination, live updates, opening animations, `[back]` history, dynamic open commands, Vault.
- **Commands** — one `ClaudeCommand` builder for every plugin: subcommands, typed arguments,
  permissions, generated help/usage, tab completion and cooldowns ([COMMANDS.md](docs/COMMANDS.md)).
- **Extensible** — register your own actions, requirement types, placeholders and pagination sources.
- **Agent-friendly** — [AGENT_GUIDE.md](docs/AGENT_GUIDE.md), JSON Schema, precise
  `file:line path: message (hint)` errors, `/claudelib validate` and `/claudelib dump-registry`.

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
[Requirements](docs/REQUIREMENTS.md) · [Recipes](docs/RECIPES.md) · [Commands](docs/COMMANDS.md) · [Schema](schema/menu.schema.json)

Working on ClaudeLib itself: [AGENTS.md](AGENTS.md) (spec, read first) · [TO-DO.md](TO-DO.md) (open tasks)
