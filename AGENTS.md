# AGENTS.md — ClaudeLib

> **Read this file first.** Project specification and working rules for **ClaudeLib**: a Paper
> **1.21.4+** library plugin that standardizes menu (GUI) syntax and command handling for all of the
> owner's plugins. Menus come from YAML (DeluxeMenus-like) or a fluent Java API; commands come from a
> fluent Java builder. It also ships colours, holograms, particles and a config file updater.
>
> This file is for coding agents working **on** ClaudeLib. Open work is tracked in [`TO-DO.md`](TO-DO.md).
> The API guide for agents working **with** ClaudeLib (in other plugins) lives in `docs/AGENT_GUIDE.md` (see §9).

---

## 1. Goals and non-goals

### Goals
1. **One standard menu format** for all of the owner's plugins — DeluxeMenus-style YAML:
   menu-level settings (title, size, type, open command, requirements, update interval) and
   per-item settings (material, slot, display_name, lore, enchantments, item_flags, click actions…).
2. **Two equal entry points**: load menus from YAML **or** build them in Java; both produce the same
   immutable `MenuDefinition`.
3. **Safe by default**: no item duplication / theft from menus, ever (see §7).
4. **Extensible**: other plugins register custom actions, requirements, placeholders and item sources.
5. **One command style**: every plugin builds its commands with the same `ClaudeCommand` builder
   (subcommands, typed arguments, flags, permissions, tab completion, help/usage messages) — see §5.6.
6. **Agent-friendly**: small, predictable API surface, JSON Schema for YAML, machine-readable
   registry dump, validation command with precise error paths, copy-paste recipes (see §9).

### Non-goals (v1)
- Folia support, Spigot/Bukkit (non-Paper) support, versions below 1.21.4.
- Anvil/sign text input GUIs, chat-based input (possible v2).
- JavaScript requirements (no Nashorn on Java 21; use built-in expression requirements instead).
- Bedrock/Geyser forms.

---

## 2. Tech stack and build

| Item | Choice |
|---|---|
| Server | Paper 1.21.4+ (`api-version: '1.21.4'`) |
| Java | 21 (toolchain) |
| Build | Gradle, Kotlin DSL, `com.gradleup.shadow` |
| Text | Adventure + MiniMessage (bundled in Paper); legacy `&` codes supported |
| Config | Bukkit `YamlConfiguration` for parsing, own typed mapper on top |
| Tests | JUnit 5 + MockBukkit (1.21 line) |
| Optional deps (softdepend) | PlaceholderAPI, Vault |

### Modules
```
claudelib/
├─ claudelib-api/      # public API only: interfaces, records, events, builders. No Paper impl code.
├─ claudelib-core/     # implementation + the actual plugin (plugin.yml, listeners, commands)
├─ claudelib-example/  # tiny example plugin that depends on ClaudeLib (used in docs + tests)
├─ docs/               # AGENT_GUIDE.md, SYNTAX.md, ACTIONS.md, REQUIREMENTS.md, RECIPES.md, COMMANDS.md, HOLOGRAMS.md, PARTICLES.md, FILES.md
└─ schema/menu.schema.json
```
- Consumers use `compileOnly("com.github.4iterokk:ClaudeLib:<tag>")` from JitPack (`maven("https://jitpack.io")`) and `depend: [ClaudeLib]` in their `plugin.yml`.
- Use classic `plugin.yml` (not `paper-plugin.yml`) so other plugins can depend on it without classloader friction.
- Base package: `dev.claudelib` (`dev.claudelib.api…`, `dev.claudelib.core…`). Change once, globally, if the owner picks another group id.

### Commands for agents
```bash
./gradlew build                 # compile + tests + shadowJar
./gradlew test                  # unit tests only
./gradlew :claudelib-core:runServer   # run-paper plugin, Paper 1.21.4 dev server
./gradlew :claudelib-api:javadoc
```

---

## 3. Architecture

```
YAML file ──► MenuParser ──► MenuDefinition (immutable) ◄── MenuBuilder (Java)
                                    │
                         MenuRegistry (id → definition, per owning plugin)
                                    │
             MenuService.open(player, id, context)
                                    │
                   MenuSession (per viewer: holder, context, page, state)
                                    │
     MenuRenderer (requirements → item selection → placeholders → ItemStack)
                                    │
     MenuListener (click/drag/close) ──► ActionExecutor ──► ClickAction chain
```

### Core types (all in `claudelib-api`)
| Type | Purpose |
|---|---|
| `ClaudeLib` | Static entry point: `ClaudeLib.api()` → `ClaudeLibApi` |
| `ClaudeLibApi` | `menus()`, `actions()`, `requirements()`, `placeholders()`, `items()` |
| `MenuService` | load / register / open / close / refresh menus |
| `MenuDefinition` | Immutable menu: id, title, size/type, items, settings |
| `MenuItemDefinition` | Immutable item: slots, priority, item template, requirements, click handlers |
| `ItemTemplate` | Material, name, lore, enchants, flags, model, etc. — rendered per viewer |
| `MenuSession` | Live open menu of one player; has `context()`, `page()`, `refresh()`, `close()` |
| `MenuContext` | Typed key/value data passed on open (`ContextKey<T>`), plus `args` |
| `ClickAction` | `void execute(ActionContext ctx)` |
| `Requirement` | `boolean test(RequirementContext ctx)` |
| `PlaceholderProvider` | Resolves `{namespace:key}` placeholders with menu context |
| `ItemSource` | Supplies dynamic items for paginated slots |
| Events | `MenuOpenEvent` (cancellable), `MenuClickEvent` (cancellable), `MenuCloseEvent`, `MenuReloadEvent` |
| `CommandService` / `ClaudeCommand` | `api.commands()`: fluent command builder (§5.6) |
| `Colorizer` | `api.colors()`: MiniMessage + legacy + hex colours anywhere (`docs/SYNTAX.md`) |
| `HologramService` | `api.holograms()`: armor stand / display / packet holograms (`docs/HOLOGRAMS.md`) |
| `ParticleService` | `api.particles()`: effects, shapes, animations (`docs/PARTICLES.md`) |
| `FileUpdater` | `api.files()`: adds missing keys to YAML files on disk (`docs/FILES.md`) |

### Rules
- `MenuDefinition` and everything inside it are **immutable** (records / unmodifiable collections). All per-player state lives in `MenuSession`.
- Inventory holder: `ClaudeMenuHolder implements InventoryHolder`; identify our inventories **only** by holder instance, never by title.
- All Bukkit/inventory interaction happens on the **main thread**. YAML loading may be async, but registry swap and inventory updates are scheduled onto the main thread.
- Each loaded menu is owned by a `Plugin`. On that plugin's disable: close its sessions, unregister its menus/actions/requirements/placeholders/commands.
- No reflection, no NMS. Paper API only.

---

## 4. YAML menu syntax (DeluxeMenus-like)

Menus live in the owning plugin's folder (default `plugins/<Plugin>/menus/*.yml`). File name (without `.yml`) is the menu id unless `id` is set. Full reference: `docs/SYNTAX.md`; validated by `schema/menu.schema.json`.

### 4.1 Full example
```yaml
# plugins/ClaudeDuels/menus/kits.yml
id: kits                         # optional, defaults to file name
menu_title: "<gradient:#ff5555:#ffaa00>Kits</gradient> <gray>({page}/{max_page})"
size: 54                         # 9..54, multiple of 9 (ignored if inventory_type set)
# rows: 6                        # alternative to size
inventory_type: CHEST            # CHEST (default), HOPPER, DISPENSER, DROPPER, ...
text_format: auto                # auto | minimessage | legacy
open_command: [kits, kit]        # registers /kits and /kit
register_command: true
update_interval: 20              # ticks; re-renders items with update: true
open_sound: "minecraft:block.chest.open 1 1"
args: [target]                   # /kits <target>  → {arg:target}
args_usage_message: "<red>Usage: /kits <player>"

open_requirement:
  requirements:
    perm:
      type: has permission
      permission: duels.kits
  deny_commands:
    - "[message] <red>No permission."

open_commands:
  - "[sound] ui.button.click"
close_commands: []

pagination:
  slots: "10-16,19-25,28-34"     # where ItemSource items go
  source: claudeduels:kits       # ItemSource registered via API

items:
  filler:
    material: GRAY_STAINED_GLASS_PANE
    slots: [0-9, 17, 18, 26, 27, 35, 36-53]
    display_name: " "
    hide_tooltip: true
    priority: 100                # lowest priority wins = shown last-resort

  close:
    material: BARRIER
    slot: 49
    display_name: "<red>Close"
    click_commands:
      - "[close]"

  next_page:
    material: ARROW
    slot: 53
    display_name: "<yellow>Next page"
    view_requirement:
      requirements:
        has_next: { type: has next page }
    click_commands:
      - "[page] next"

  profile:
    material: PLAYER_HEAD
    skull_owner: "{player}"      # name, uuid, or texture:<base64> / url:<textures url>
    slot: 4
    update: true
    display_name: "<aqua>{player}"
    lore:
      - "<gray>Wins: <white>%duels_wins%"   # PlaceholderAPI if installed
      - ""
      - "<yellow>Left-click <gray>— stats"
      - "<yellow>Right-click <gray>— settings"
    left_click_commands:
      - "[open] stats {player}"
    right_click_commands:
      - "[open] settings"
    click_requirement:
      requirements:
        cooldown: { type: cooldown, key: profile, ticks: 10 }
      deny_commands:
        - "[actionbar] <red>Slow down!"

  vip_kit:
    material: DIAMOND_SWORD
    slot: 22
    priority: 1
    amount: 1
    display_name: "<gold><bold>VIP Kit"
    lore: ["<gray>Only for VIPs"]
    enchantments:
      - "sharpness:5"            # key:level, namespaced keys allowed (minecraft:sharpness)
    item_flags: [HIDE_ENCHANTS, HIDE_ATTRIBUTES]
    unbreakable: true
    glow: true                   # enchantment glint override
    custom_model_data: 1001
    item_model: "claudeduels:vip_sword"   # 1.21.4 item_model
    view_requirement:
      requirements:
        vip: { type: has permission, permission: duels.vip }
    click_commands:
      - "[console] kit give {player} vip"
      - "[message] <green>VIP kit selected"
      - "[close]"
```

### 4.2 Menu-level keys
| Key | Type | Default | Notes |
|---|---|---|---|
| `id` | string | file name | `[a-z0-9_-]+`, unique per owning plugin |
| `menu_title` | text | **required** | Placeholders resolved per viewer |
| `size` / `rows` | int | 27 / 3 | Mutually exclusive |
| `inventory_type` | enum | `CHEST` | Bukkit `InventoryType` names |
| `text_format` | enum | `auto` | `auto` = MiniMessage if contains `<…>`, else legacy `&` |
| `open_command` | string \| list | — | Registered dynamically via CommandMap |
| `register_command` | bool | `true` if `open_command` set | |
| `args` | list | — | Named command args → `{arg:<name>}` |
| `args_usage_message` | text | — | |
| `update_interval` | int ticks | `0` (off) | Only items with `update: true` re-render |
| `open_requirement` | requirement block | — | §4.5 |
| `open_commands` / `close_commands` | action list | — | §4.4 |
| `open_sound` | sound string | — | `key volume pitch` |
| `pagination` | block | — | `slots`, `source`, optional `empty_item` |
| `items` | map | — | §4.3 |

### 4.3 Item keys
| Key | Type | Notes |
|---|---|---|
| `material` | Material or special | Special: `head-<name>`, `basehead-<base64>`, `placeholder-<%papi%>`, `source` (pagination) |
| `slot` / `slots` | int / list | Ranges: `"10-16"`, lists, or mixed |
| `priority` | int | Lower = higher priority; first item whose `view_requirement` passes wins a slot |
| `update` | bool | Re-render on `update_interval` / `[refresh]` |
| `amount` / `dynamic_amount` | int / text | `dynamic_amount` accepts a placeholder, clamped 1..99 |
| `display_name` | text | Italic disabled by default |
| `lore` | list of text | A line that resolves to a list placeholder expands into multiple lines |
| `enchantments` | list `key:level` | Unsafe levels allowed |
| `item_flags` | list | Bukkit `ItemFlag`; `ALL` shortcut |
| `unbreakable` | bool | |
| `glow` | bool | `setEnchantmentGlintOverride` |
| `hide_tooltip` | bool | 1.21.4 hide tooltip |
| `tooltip_style` | namespaced key | |
| `custom_model_data` | int | |
| `item_model` | namespaced key | 1.21.4 |
| `skull_owner` | text | name / uuid / `texture:<base64>` |
| `color` | `#RRGGBB` or `r,g,b` | Leather armor, potions |
| `potion_effects` | list `type;duration;amplifier` | |
| `banner_patterns` | list `COLOR:PATTERN` | |
| `trim` | `material:pattern` | Armor trims |
| `nbt_pdc` | map | Persistent data container `namespace:key: value` |
| `view_requirement` | requirement block | Decides visibility |
| `click_requirement` | requirement block | Checked before any click handler |
| `click_commands` | action list | Any click (fallback) |
| `left_click_commands`, `right_click_commands`, `shift_left_click_commands`, `shift_right_click_commands`, `middle_click_commands`, `drop_click_commands`, `number_key_commands` | action list | Specific click wins over `click_commands` |
| `left_click_requirement`, `right_click_requirement`, … | requirement block | Per click type |

### 4.4 Click actions
Format: `"[type] arguments"`, optional modifiers before the type: `"<delay=20> <chance=50> [message] Hi"`.

| Action | Example |
|---|---|
| `[player]` | `[player] spawn` (runs as player) |
| `[console]` | `[console] give {player} diamond 1` |
| `[op]` | disabled by default (`allow-op-action: false` in config) |
| `[message]` | `[message] <green>Hello {player}` |
| `[broadcast]` | `[broadcast] <gold>{player} opened kits` |
| `[actionbar]` | `[actionbar] <red>Cooldown` |
| `[title]` | `[title] <gold>Title;<gray>Subtitle;10;40;10` |
| `[sound]` | `[sound] minecraft:entity.player.levelup 1 1` |
| `[open]` | `[open] stats {player}` (menu id + args; `plugin:id` for other plugins' menus) |
| `[back]` | Reopen previous menu in the session's history stack |
| `[close]` | Close inventory |
| `[refresh]` | Re-render the current menu |
| `[page]` | `[page] next` / `prev` / `3` |
| `[connect]` | `[connect] lobby` (BungeeCord/Velocity plugin message) |
| `[give_money]` / `[take_money]` | Vault, only if present |
| `[set_state]` | `[set_state] tab=2` — session-local variable, readable as `{state:tab}` |

Custom actions: registered by other plugins under a namespaced key, used as `[claudeduels:queue] ranked`.

### 4.5 Requirements
```yaml
view_requirement:
  minimum_requirements: 1        # optional; default = all must pass
  stop_at_success: false
  requirements:
    <name>:
      type: <type>
      # type-specific keys
      optional: false
      success_commands: []
      deny_commands: []
  deny_commands: []              # block-level, runs if the block fails
```
Built-in types: `has permission`, `!has permission`, `string equals`, `string equals ignorecase`, `string contains`, `regex matches`, `==`, `!=`, `>`, `>=`, `<`, `<=` (with `input` / `output`, numeric after placeholder resolution), `has item` (material, amount, name/lore match), `has exp` (levels or points), `has money` (Vault), `is near` (world, x/y/z, distance), `cooldown` (key, ticks), `has next page`, `has previous page`. Prefix any type with `!` to invert.

### 4.6 Placeholders
- Built-in, curly braces: `{player}`, `{player_uuid}`, `{player_displayname}`, `{menu_id}`, `{page}`, `{max_page}`, `{arg:<name>}`, `{state:<key>}`, `{ctx:<key>}` (Java `MenuContext` values), `{item:<key>}` (fields of the current pagination entry).
- PlaceholderAPI `%…%` resolved if installed, after built-ins.
- Custom: `{namespace:key}` via `PlaceholderProvider`.
- Resolution order: built-in → custom providers → PAPI → text parsing (MiniMessage/legacy). User-supplied values (player names, args) are **escaped** before MiniMessage parsing to prevent tag injection.

---

## 5. Java API

### 5.1 Load YAML menus from another plugin
```java
public final class DuelsPlugin extends JavaPlugin {
    @Override public void onEnable() {
        saveResource("menus/kits.yml", false);
        MenuService menus = ClaudeLib.api().menus();
        LoadResult result = menus.loadDirectory(this, getDataFolder().toPath().resolve("menus"));
        result.errors().forEach(e -> getLogger().warning(e.toString())); // file:line path: message
    }
}
```

### 5.2 Open with context
```java
ClaudeLib.api().menus().open(player, MenuId.of(this, "kits"),
        MenuContext.builder()
                .put(Keys.ARENA, arena)      // ContextKey<Arena>
                .arg("target", target.getName())
                .build());
```

### 5.3 Build a menu in Java (same result as YAML)
```java
MenuDefinition confirm = Menu.builder(this, "confirm")
        .title("<red>Are you sure?")
        .rows(3)
        .item(MenuItem.builder()
                .slot(11)
                .item(ItemTemplate.of(Material.LIME_WOOL).name("<green>Yes"))
                .onClick(ClickType.LEFT, ctx -> {
                    ctx.context().get(Keys.CALLBACK).run();
                    ctx.session().close();
                }))
        .item(MenuItem.builder()
                .slot(15)
                .item(ItemTemplate.of(Material.RED_WOOL).name("<red>No"))
                .actions("[back]"))           // string actions work in Java too
        .build();
ClaudeLib.api().menus().register(confirm);
```

### 5.4 Extend
```java
ClaudeLibApi api = ClaudeLib.api();

api.actions().register(this, "queue", ctx -> queue.join(ctx.player(), ctx.argument()));
// YAML: "[claudeduels:queue] ranked"

api.requirements().register(this, "in queue", RequirementFactory.of(
        cfg -> ctx -> queue.contains(ctx.player())));

api.placeholders().register(this, "elo", (ctx, key) -> String.valueOf(stats.elo(ctx.player())));
// YAML: "{claudeduels:elo}"

api.items().registerSource(this, "kits", ctx -> kits.all().stream()
        .map(kit -> PageEntry.of(kit.icon())
                .field("name", kit.name())               // {item:name}
                .onClick(c -> kits.select(c.player(), kit)))
        .toList());
```

### 5.5 API rules
- Every public type has Javadoc with **at least one usage example**.
- Methods return `Result`-style objects or throw documented unchecked exceptions (`MenuNotFoundException`, `MenuParseException`). No silent `null` returns; use `Optional`.
- Nothing in `claudelib-api` references `claudelib-core`. Breaking changes to `claudelib-api` require a major version bump and an entry in `CHANGELOG.md`.

### 5.6 Commands
All commands of plugins built on ClaudeLib use one builder; never write raw `CommandExecutor`s or
`plugin.yml` `commands:` entries for them. Full reference: `docs/COMMANDS.md`.
```java
static final Argument<Player> TARGET = Argument.player("target");
static final Argument<Integer> ROUNDS = Argument.integer("rounds", 1, 10).optional(3);

ClaudeCommand.builder(this, "duel")
        .aliases("d")
        .description("Duel commands")
        .permission("duels.use")
        .subcommand(ClaudeCommand.sub("challenge")
                .playerOnly()
                .argument(TARGET)
                .argument(ROUNDS)
                .executes(ctx -> duels.challenge(ctx.player(), ctx.get(TARGET), ctx.get(ROUNDS))))
        .subcommand(ClaudeCommand.sub("accept").playerOnly().executes(ctx -> duels.accept(ctx.player())))
        .register();
```
- Registered dynamically through the CommandMap (fallback prefix = owning plugin name); unregistered
  when the owning plugin disables.
- Auto help (node without executor), usage (`/duel challenge <target> [rounds]`), permission and
  sender checks, argument parsing errors and cooldowns use ClaudeLib's `messages.yml` (`command-*` keys).
- Permission of a node is required together with the permissions of all its parents; nodes the sender
  cannot use are hidden from help and tab completion.
- Flags are trailing tokens declared on the node: `Flag.of("silent").aliases("s")` → `-silent`/`-s`
  (`ctx.has(SILENT)`), `Flag.value("days", type)` → `-days:7` (`ctx.find(DAYS)`); same syntax as action flags.
- Executors run on the main thread; `CommandException` (`ctx.fail("<red>...")`) sends its text to the sender.

---

## 6. Plugin-side features

- `/claudelib reload [plugin]` — reload menus (closes open sessions of reloaded menus gracefully, then reopens if `reopen-on-reload: true`).
- `/claudelib open <menu> [player] [args…]`
- `/claudelib list [plugin]`
- `/claudelib validate <plugin:menu|file>` — parse and print all errors/warnings with YAML path and line.
- `/claudelib dump-registry` — writes `plugins/ClaudeLib/registry.json` (all actions, requirements, placeholders, item sources, menus, commands, holograms and particle animations with their arguments and owning plugin). For agents and docs.
- `/claudelib debug <player>` — show session state (menu, page, state vars, history).
- Permissions: `claudelib.admin`, `claudelib.command.<sub>`.
- `config.yml`: `allow-op-action`, `default-text-format`, `click-cooldown-ticks` (global anti-spam, default 2), `reopen-on-reload`, `debug`.
- Messages in `messages.yml` (MiniMessage).
- bStats optional, off by default.

---

## 7. Safety requirements (must have tests)

1. Cancel **all** `InventoryClickEvent` / `InventoryDragEvent` where the top inventory holder is `ClaudeMenuHolder`, including clicks in the player's own inventory (shift-click, double-click collect, number-key swap, offhand swap `F`, drop keys).
2. Never give menu items to players; menu items carry a PDC marker `claudelib:menu_item`. A listener removes any such item found in a player inventory on join/close (defense in depth).
3. Close all sessions on `ClaudeLib` disable and on owning-plugin disable.
4. Global per-player click cooldown to prevent macro spam of console actions.
5. Escape player-controlled strings before MiniMessage parsing; never pass raw args into `[console]` without placeholder escaping of `;`, newlines and leading `/`; in `[console]`/`[op]` a value is one word and no selector unless written `{name...}`. Values are never re-scanned for placeholders.
6. `[op]` action disabled by default.
7. Opening a menu from inside a click handler is scheduled for the next tick (avoids Bukkit inventory state bugs).
8. A failed payment stops the rest of its action list; an item whose `view_requirement` no longer passes is not clickable.

---

## 8. Error handling and validation

- Parsing never throws on bad user YAML — it collects `ConfigError(file, line, path, severity, message, hint)`.
- Bad item → item skipped with error; bad menu-level key → menu not registered with error.
- Unknown action/requirement type → error with "did you mean …" suggestion (Levenshtein over registered keys).
- `schema/menu.schema.json` is the single source of truth for keys; a unit test checks parser and schema list the same keys.

---

## 9. Agent-friendliness (deliverables, not optional)

Agents in **other** plugins must be able to use ClaudeLib correctly without reading its source.

1. **`docs/AGENT_GUIDE.md`** (≤ 300 lines): what ClaudeLib is, how to add the dependency, the 5 most common tasks as copy-paste recipes (load YAML menus, open with context, Java builder, custom action, paginated list), full list of action/requirement/placeholder keys in tables, and a "common mistakes" section. Written so it can be pasted into another project's `AGENTS.md` / `CLAUDE.md`.
2. **`docs/SYNTAX.md`, `ACTIONS.md`, `REQUIREMENTS.md`, `RECIPES.md`** — full human references.
3. **`schema/menu.schema.json`** (JSON Schema draft 2020-12) — agents and IDEs (YAML language server: `# yaml-language-server: $schema=…`) validate menus offline.
4. **`llms.txt`** at repo root — short index linking the docs above.
5. **`/claudelib validate`** and **`/claudelib dump-registry`** (§6) — agents verify their work on a running server.
6. **Consistent naming**: YAML keys `snake_case`; Java builder methods mirror YAML keys in camelCase (`display_name` ↔ `.name(...)` is the only alias, documented); action keys lower-case; every extension point is namespaced `plugin:key`.
7. **Examples compile**: every code block in `docs/` comes from `claudelib-example` and is checked by the build (snippet extraction test), so docs cannot rot.

---

## 10. Rules for agents working in this repo

- Read this file and `docs/SYNTAX.md` before changing parsing or the API. Pick work from `TO-DO.md`
  and tick it off (or remove it) in the same commit that finishes it.
- Keep `claudelib-api` minimal; if something can live in core, it goes in core.
- When adding a YAML key: update parser, `ItemTemplate`/definition, `menu.schema.json`, `docs/SYNTAX.md`, `AGENT_GUIDE.md` table, and a test — in the same commit.
- When adding an action/requirement: register it, document it in `ACTIONS.md`/`REQUIREMENTS.md`, add a test.
- No blocking I/O on the main thread. No NMS/reflection. No new hard dependencies.
- Code style: Java 21 (records, sealed interfaces, pattern matching ok), 4-space indent, `final` classes by default, no wildcard imports.
- Commits: Conventional Commits (`feat(parser): …`). Push to git after each finished task.
- Final message to the owner after a task: **one short line**, e.g. `Complete. Pushed to git.`
