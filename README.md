# ClaudeLib

A shared toolkit for Paper **1.21.4+** plugins. It gives every plugin the same way to do the common
work (menus, commands, text, holograms, particles and config files), so plugins look and behave
alike and stay short.

```java
ClaudeLibApi api = ClaudeLib.api();
api.menus()        // GUI menus from YAML or a Java builder
api.commands()     // commands with subcommands, typed arguments, flags, help and tab completion
api.actions()      // "[actionbar] Hi -d:3s" action lines, usable anywhere (menus, holograms, your code)
api.colors()       // MiniMessage + &a + &#0098FF + §x hex, mixed in one string
api.holograms()    // armor stand, display entity or client-side packet holograms
api.particles()    // effects, shapes, tick-based animations and presets
api.files()        // adds new keys to users' config/messages/menu files, keeping their values
```

## Features

| Area | What you get | Docs |
|---|---|---|
| **Menus (GUI)** | DeluxeMenus-style YAML **or** a fluent Java builder, both producing the same immutable definition. Requirements, pagination, live updates, opening animations, `[back]` history, dynamic open commands, PlaceholderAPI, Vault. **Safe by default:** every click and drag in a menu is cancelled, menu items carry a PDC marker and are removed if they ever leak. | [SYNTAX](docs/SYNTAX.md) · [RECIPES](docs/RECIPES.md) |
| **Commands** | One `ClaudeCommand` builder for every plugin: subcommands, aliases, typed arguments (player, number, world, material, enum, custom), trailing flags (`-silent`, `-days:7`), inherited permissions, sender checks, cooldowns, generated help/usage and tab completion. No `plugin.yml` entries. | [COMMANDS](docs/COMMANDS.md) |
| **Actions** | 24 built-in actions (`[message]`, `[title]`, `[sound]`, `[bossbar]`, `[effect]`, `[console]`, `[particle]`...) with flags and `<delay>`/`<chance>` modifiers. Plugins register their own. | [ACTIONS](docs/ACTIONS.md) |
| **Requirements** | Permission, string/number comparisons, items, exp, money, distance, cooldowns, pages. Custom requirement types. | [REQUIREMENTS](docs/REQUIREMENTS.md) |
| **Text & colours** | MiniMessage, `&` codes, `&#RRGGBB`, `§x` hex and `<#RRGGBB>` mixed freely, cached; placeholders `{player}`, `{arg:x}`, custom providers and PlaceholderAPI; player input escaped. | [SYNTAX](docs/SYNTAX.md) |
| **Holograms** | `ARMOR_STAND`, `DISPLAY` and client-side `PACKET` (packetevents) backends; text and item lines, per-viewer text, click handlers and actions, live updates. | [HOLOGRAMS](docs/HOLOGRAMS.md) |
| **Particles** | Effects, shapes (circle, helix, star, heart, lightning...), tick-based animations, presets (`ban`, `kick`, `freeze`, `celebrate`...); Bukkit backend or async packet backend. | [PARTICLES](docs/PARTICLES.md) |
| **File updater** | `update(this, "config.yml")` creates the file or adds keys (with comments) introduced in a new version; user values are never changed. | [FILES](docs/FILES.md) |

Everything a plugin registers (menus, commands, actions, holograms, animations...) is cleaned up
automatically when that plugin disables.

## A taste

```java
// Commands: /duel challenge <target> [rounds] [-ranked]
ClaudeCommand.builder(this, "duel")
        .permission("duels.use")
        .subcommand(ClaudeCommand.sub("challenge")
                .playerOnly()
                .arguments(TARGET, ROUNDS)
                .flag(RANKED)
                .executes(ctx -> duels.challenge(ctx.player(), ctx.get(TARGET), ctx.get(ROUNDS), ctx.has(RANKED))))
        .register();

// Menus from plugins/YourPlugin/menus/*.yml
ClaudeLib.api().menus().loadDirectory(this, getDataFolder().toPath().resolve("menus"));

// Holograms and particles
Hologram.builder(this, "spawn").type(HologramType.DISPLAY).location(loc).line("<gold>Spawn").spawn();
ClaudeLib.api().particles().play(this, ParticlePresets.ban(), target.getLocation());

// Config files that grow with your plugin
ClaudeLib.api().files().update(this, "config.yml");
```

```yaml
# plugins/YourPlugin/menus/kits.yml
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

## Use it in your plugin

1. Put `ClaudeLib.jar` in `plugins/` (optional: PlaceholderAPI, Vault, packetevents).
2. Add `depend: [ClaudeLib]` to your `plugin.yml`.
3. Depend on the API with `compileOnly` (publish it locally with `./gradlew :claudelib-api:publishToMavenLocal`):

```kotlin
repositories { mavenLocal(); maven("https://repo.papermc.io/repository/maven-public/") }
dependencies { compileOnly("dev.claudelib:claudelib-api:<version>") }
```

Start with the [agent guide](docs/AGENT_GUIDE.md): setup, copy-paste recipes for every area, all keys
and common mistakes. It is written to be pasted into another project's `AGENTS.md` / `CLAUDE.md`.

## Tooling

- `/claudelib validate <plugin:menu|file>` — menu errors with `file:line path: message (hint)`.
- `/claudelib dump-registry` — `registry.json` with every action, requirement, placeholder, menu,
  command, hologram and particle animation currently registered.
- `/claudelib reload [plugin]`, `/claudelib open`, `/claudelib list`, `/claudelib debug <player>`.
- [schema/menu.schema.json](schema/menu.schema.json) — JSON Schema for menu files (IDE validation).

## Modules

| Module | Purpose |
|---|---|
| `claudelib-api` | Public API: depend on it with `compileOnly`, never shade it |
| `claudelib-core` | The plugin (`ClaudeLib.jar`) |
| `claudelib-example` | Example plugin; every Java snippet in `docs/` is compiled from it |

## Build

```bash
./gradlew build
```

The plugin jar is `claudelib-core/build/libs/ClaudeLib-<version>.jar`. `./gradlew :claudelib-core:runServer`
starts a Paper 1.21.4 test server with ClaudeLib and the example plugin.

## Docs

[Agent guide](docs/AGENT_GUIDE.md) · [Syntax](docs/SYNTAX.md) · [Commands](docs/COMMANDS.md) ·
[Actions](docs/ACTIONS.md) · [Requirements](docs/REQUIREMENTS.md) · [Recipes](docs/RECIPES.md) ·
[Holograms](docs/HOLOGRAMS.md) · [Particles](docs/PARTICLES.md) · [File updater](docs/FILES.md) ·
[Changelog](CHANGELOG.md)

Working on ClaudeLib itself: [AGENTS.md](AGENTS.md) (spec, read first) · [TO-DO.md](TO-DO.md) (open tasks)
