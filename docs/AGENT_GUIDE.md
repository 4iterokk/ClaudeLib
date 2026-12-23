# ClaudeLib — Agent Guide

> Paste this file into another project's `AGENTS.md` / `CLAUDE.md` (or link it) so coding agents can build menus
> with ClaudeLib without reading its source. Full references: [SYNTAX.md](SYNTAX.md),
> [ACTIONS.md](ACTIONS.md), [REQUIREMENTS.md](REQUIREMENTS.md), [RECIPES.md](RECIPES.md), [HOLOGRAMS.md](HOLOGRAMS.md), [PARTICLES.md](PARTICLES.md), [FILES.md](FILES.md), [COMMANDS.md](COMMANDS.md).

## What it is
ClaudeLib is a **Paper 1.21.4+** library plugin that gives every plugin one standard menu (GUI)
format. A menu comes from **YAML** (DeluxeMenus-style) **or** a fluent **Java builder**; both produce
the same immutable `MenuDefinition`. ClaudeLib handles rendering, placeholders, click actions,
requirements, pagination, live updates, `[back]` history, open commands and **anti-dupe safety**
(every click in a menu is cancelled, menu items carry a PDC marker and are purged if they leak).

## Add the dependency
The API is served by [JitPack](https://jitpack.io/#4iterokk/ClaudeLib) from git tags (`v2.2.1`, …).
```kotlin
// build.gradle.kts
repositories {
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://jitpack.io")
}
dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.4-R0.1-SNAPSHOT")
    compileOnly("com.github.4iterokk:ClaudeLib:v2.2.1")
}
```
In `plugin.yml` (classic, not `paper-plugin.yml`) add `depend: [ClaudeLib]`. Put `ClaudeLib.jar` (from `claudelib-core`) in `plugins/`. Never shade `claudelib-api`.

## Mental model
| Thing | Where | Notes |
|---|---|---|
| `ClaudeLib.api()` | entry point | `menus()`, `actions()`, `requirements()`, `placeholders()`, `items()`, `colors()`, `holograms()`, `particles()`, `files()`, `commands()` |
| `MenuId` | `plugin:id` | `MenuId.of(this, "kits")` → `yourplugin:kits` (plugin name lower-cased) |
| `MenuDefinition` | immutable | from YAML or `Menu.builder(...)` |
| `MenuSession` | per open menu | page, state vars, `refresh()`, `close()`, history |
| `MenuContext` | passed on open | typed `ContextKey<T>` values (`{ctx:key}`) + string args (`{arg:name}`) |
| Action line | `"[type] args -flag:v"` | `"<delay=20> <chance=50> [sound] ui.button.click -p:2"` |
| Requirement block | YAML map | `requirements:` + optional `minimum_requirements`, `deny_commands` |

Your extensions are namespaced by your plugin name: action `heal` from `ClaudeExample` is used as
`[claudeexample:heal]`, placeholder `coins` as `{claudeexample:coins}`, requirement `has coins` as
`type: claudeexample:has coins`, item source `warps` as `source: claudeexample:warps`. Everything you register is removed automatically when your plugin disables.

## Recipe 1 — load YAML menus
<!-- snippet:load-yaml -->
```java
saveResource("menus/main.yml", false);
saveResource("menus/warps.yml", false);
MenuService menus = ClaudeLib.api().menus();
LoadResult result = menus.loadDirectory(this, getDataFolder().toPath().resolve("menus"));
result.errors().forEach(e -> getLogger().warning(e.toString())); // file:line path: message
```

```yaml
# src/main/resources/menus/main.yml  (id = file name: main)
# yaml-language-server: $schema=https://raw.githubusercontent.com/4iterokk/ClaudeLib/master/schema/menu.schema.json
menu_title: "<gold>Main menu"
rows: 3
open_command: [mainmenu]
items:
  filler:                  # lower priority number wins; filler (100) loses everywhere
    { material: GRAY_STAINED_GLASS_PANE, slots: [0-26], hide_tooltip: true, priority: 100 }
  close: { material: BARRIER, slot: 22, display_name: "<red>Close", click_commands: ["[close]"] }
```

## Recipe 2 — open with context
<!-- snippet:context-keys -->
```java
/** Context keys used by the example menus. */
public static final class Keys {
    public static final ContextKey<Runnable> CALLBACK = ContextKey.of("callback", Runnable.class);
    public static final ContextKey<String> REASON = ContextKey.of("reason", String.class);

    private Keys() {
    }
}
```
<!-- snippet:open-with-context -->
```java
ClaudeLib.api().menus().open(player, MenuId.of(this, "confirm"),
        MenuContext.builder()
                .put(Keys.CALLBACK, action)        // ContextKey<Runnable>
                .put(Keys.REASON, reason)          // shown via {ctx:reason}
                .build());
```

`open(...)` returns `OpenResult`: `OPENED`, `SCHEDULED` (called from a click handler or async — it
opens next tick), `DENIED` (open requirement failed) or `CANCELLED` (`MenuOpenEvent` cancelled).

## Recipe 3 — Java builder
<!-- snippet:java-builder -->
```java
MenuDefinition confirm = Menu.builder(this, "confirm")
        .title("<red>Are you sure? <gray>{ctx:reason}")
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
                .actions("[back]"))                // string actions work in Java too
        .build();
ClaudeLib.api().menus().register(confirm);
```

Builder methods mirror YAML keys in camelCase; the only alias is `display_name` ↔ `.name(...)`.
`ctx.session()` throws if there is no session (only during open-requirement deny actions).

## Recipe 4 — custom action, requirement, placeholder
<!-- snippet:extend -->
```java
ClaudeLibApi api = ClaudeLib.api();

// YAML: "[claudeexample:heal] 10"
api.actions().register(this, "heal", ctx -> {
    double max = ctx.player().getAttribute(Attribute.MAX_HEALTH).getValue();
    double amount = ctx.argument().isBlank() ? max : Double.parseDouble(ctx.argument());
    ctx.player().setHealth(Math.min(max, ctx.player().getHealth() + amount));
}, "[claudeexample:heal] [amount]");

// YAML: { type: claudeexample:has coins, amount: 50 }
api.requirements().register(this, "has coins", RequirementFactory.of(cfg -> {
    int amount = cfg.requireInt("amount");
    return ctx -> coins.getOrDefault(ctx.player().getUniqueId(), 0) >= amount;
}), "amount: <int>");

// YAML: "{claudeexample:coins}"
api.placeholders().register(this, "coins",
        (ctx, key) -> String.valueOf(coins.getOrDefault(ctx.player().getUniqueId(), 0)));
```

`ctx.argument()` is the text after `]` with placeholders resolved. Throw `RequirementConfigException`
from a factory for bad YAML (becomes a load error with file and line).
For flags (`-amount:5 -silent`) register an `ActionType` (see `docs/ACTIONS.md`) and read `ctx.args()`.

## Recipe 6 — run actions outside menus
`ActionScript coinReward = api.actions().compile(this, lines)` once (problems in `errors()`), then:
<!-- snippet:action-script-run -->
```java
coinReward.run(player, MenuContext.builder().arg("amount", "25").build());   // {arg:amount}
// one-off lines:
ClaudeLib.api().actions().run(this, player, "[actionbar] <green>Saved! -d:3s");
```

## Recipe 5 — paginated list
<!-- snippet:item-source -->
```java
// YAML: pagination: { slots: "10-16,19-25,28-34", source: claudeexample:warps }
api.items().registerSource(this, "warps", ctx -> warps.values().stream()
        .sorted((a, b) -> a.name().compareTo(b.name()))
        .map(warp -> PageEntry.of(warp.icon())
                .field("name", warp.name())                    // {item:name}
                .onClick(c -> {
                    if (warp.location() != null) {
                        c.player().teleport(warp.location());
                    }
                    c.session().close();
                }))
        .toList());
```

```yaml
menu_title: "<dark_aqua>Warps <gray>({page}/{max_page})"
size: 54
pagination:
  slots: "10-16,19-25,28-34"
  source: claudeexample:warps
items:
  entry:
    material: source          # template applied to every entry (name/lore/actions)
    display_name: "<aqua>{item:name}"
  next_page: { material: ARROW, slot: 53, click_commands: ["[page] next"] }
```

## Recipe 7 — colours anywhere
All formats mix freely (a legacy colour ends earlier `&l`/`&o`, not MiniMessage tags). Also `colorizeItem`/`colorizeLore` (no italics), `toMiniMessage`, `strip`; never colorize raw player input.
<!-- snippet:colors -->
```java
Colorizer colors = ClaudeLib.api().colors();   // MiniMessage, &a, &#0098FF, §x§0§0§9§8§F§F, <#0098FF>
player.sendMessage(colors.colorize("&#0098FFYou have <bold>" + coins.get(player.getUniqueId()) + "</bold> &6coins"));
player.sendMessage(colors.colorize(player, "&7Balance: &a%vault_eco_balance%"));   // + PlaceholderAPI
String scoreboardTitle = colors.legacy("&x&0&0&9&8&F&FCoins");   // "§x§0§0§9§8§f§fCoins"
```

## Recipe 8 — holograms
`Hologram.builder(this, "id").type(HologramType.DISPLAY).location(loc).lines("<gold>Title", "&7%server_online%").item(stack).onClick(c -> ...).actions("[open] shop").spawn()`
returns a live `Hologram`: `setLine`, `addLine`, `removeLine`, `teleport`, `refresh`, `show/hide(player)`, `delete`.
Types: `ARMOR_STAND` (legacy) and `DISPLAY` (default; billboard, background, shadow, scale) are real entities with the same text for everyone;
`PACKET` is client-side via the **packetevents** plugin with per-viewer `{player}` / PAPI — check `holograms().isAvailable(HologramType.PACKET)`
and add `softdepend: [packetevents]`. Not saved: spawn in `onEnable`; removed when your plugin disables. Main thread only. See [HOLOGRAMS.md](HOLOGRAMS.md).

## Recipe 9 — particles and animations
`particles().spawn(ParticleEffect.dust(Color.RED, 1f).count(5), loc)`, `draw(effect, Shape.circle(1.5, 40), loc)`. Shapes: `line circle arc disc sphere helix polygon star cube cross heart lightning path` + `translate scale rotateX/Y/Z face plus portion`.
Animations: `ParticleAnimation.builder().stage(0, 20, f -> f.draw(e, shape, 0, 1, 0)).at(20, f -> f.sound(s)).build()`, then `particles().play(this, anim, ParticleTarget.at(loc))` / `follow(entity)` → `ParticleTask` (`cancel()`, `whenDone(t -> ...)` on the main thread). Presets: `ParticlePresets.ban() kick() freeze() celebrate() teleport() aura(color)`.
Backend `AUTO` = `PACKET` (packetevents; frames rendered **async**, so never touch the world inside a renderer) else `BUKKIT` (main thread). See [PARTICLES.md](PARTICLES.md).

## Recipe 10 — auto-update config files
Replace `saveDefaultConfig()` / `saveResource(...)` with `ClaudeLib.api().files().update(this, "config.yml")`, then `reloadConfig()`: creates the file, or adds keys (with comments) that exist in the jar copy but not on disk; user values are never changed, the file is only rewritten when something is missing (old copy → `config.yml.bak`).
`UpdateOptions.builder().ignore("items").removeObsolete(true).versionKey("config-version").build()` — `ignore` user-managed sections (menu `items`, custom message lists). Call before loading the file, in `onEnable` and your reload command. See [FILES.md](FILES.md).

## Recipe 11 — commands (one style for all plugins)
`ClaudeCommand.builder(this, "duel").aliases("d").permission("duels.use").subcommand(ClaudeCommand.sub("challenge").playerOnly().argument(TARGET).argument(ROUNDS).executes(ctx -> challenge(ctx.player(), ctx.get(TARGET), ctx.get(ROUNDS)))).register()`
with `static final Argument<Player> TARGET = Argument.player("target")`, `Argument.integer("rounds", 1, 10).optional(3)`. No `plugin.yml` `commands:` entry. Help, usage, permission/sender checks, parse errors, cooldowns and tab completion are generated (`command-*` in ClaudeLib's `messages.yml`). Trailing flags: `.flag(Flag.of("silent").aliases("s"))` → `/ban Steve griefing -s`, `ctx.has(SILENT)`; value flags `Flag.value("days", ArgumentTypes.integer())` → `-days:7`. Abort with `ctx.fail("<red>...")`. See [COMMANDS.md](COMMANDS.md).

## Recipe 12 — real items (kits, rewards, plugin items)
`ClaudeLib.api().itemBuilders().of(Material.DIAMOND).name("<aqua>Gem").lore("<gray>Shiny").glow(true).build()`, or `fromConfig(section, Material.STONE)` with keys `material`, `name`, `lore`, `glow`, `enchantments`, `flags`, `custom_model_data`, `item_model`, `color`, `skull_owner`. See [ITEMS.md](ITEMS.md).

## Menu keys

| Key | Type | Default | Notes |
|---|---|---|---|
| `id` | string | file name | `[a-z0-9_-]+`; used by `[open] <id>` |
| `menu_title` | text | **required** | placeholders allowed; title changes trigger a reopen |
| `size` / `rows` | int | 27 / 3 | mutually exclusive; size 9..54 multiple of 9 |
| `inventory_type` | enum | `CHEST` | `CHEST HOPPER DISPENSER DROPPER BARREL SHULKER_BOX` |
| `text_format` | enum | config (`auto`) | `auto` = MiniMessage + legacy/hex codes mixed; `minimessage`; `legacy` (`<` literal) |
| `open_command` | string/list | — | registered dynamically; `register_command: false` to skip |
| `args` / `args_usage_message` | list / text | — | `/cmd <a> <b>` → `{arg:a}`; last arg takes the rest |
| `update_interval` | ticks | 0 | items with `update: true` re-render |
| `open_requirement` | block | — | checked before opening; deny actions run on failure |
| `open_commands` / `close_commands` | actions | — | close actions only on a real close (not on switch) |
| `open_sound` | text | — | `"minecraft:block.chest.open 1 1"` |
| `pagination` | block | — | `slots`, `source`, `empty_item` |
| `animation` | block | — | optional: `frames: {0: [13], 2: "12,14"}` tick → slots; `sound`, `finish_sound`, `placeholder`, `skip_on_click`, `finish_commands` (SYNTAX.md#animation) |
| `items` | map | — | item key → item |

## Item keys

| Key | Notes |
|---|---|
| `material` | `STONE`, `minecraft:stone`, `head-<name>`, `basehead-<base64>`, `placeholder-<%papi%>`, `source` |
| `slot` / `slots` | `13`, `"10-16"`, `[0-8, 17, "36-44"]` |
| `priority` | lower wins; first item whose `view_requirement` passes is shown; tie → later item |
| `amount` / `dynamic_amount` | 1..99 / placeholder text |
| `display_name`, `lore` | text; a lore line resolving to multi-line text expands |
| `enchantments`, `item_flags` | `["sharpness:5"]`; Bukkit `ItemFlag` names or `ALL` |
| `update`, `unbreakable`, `glow`, `hide_tooltip` | booleans; `update` re-renders every `update_interval` |
| `tooltip_style`, `item_model`, `custom_model_data` | namespaced keys; int |
| `skull_owner` | name, uuid, `texture:<base64>`, `url:<textures url>` |
| `color`, `nbt_pdc` | `#RRGGBB` or `r,g,b`; `{ "myplugin:id": "x" }` |
| `potion_effects`, `banner_patterns`, `trim` | `["speed;200;1"]`, `["RED:STRIPE_TOP"]`, `gold:sentry` |
| `view_requirement` | block deciding visibility (its actions never run) |
| `click_commands` / `click_requirement` | any click (fallback) |
| `left_click_*`, `right_click_*`, `shift_left_click_*`, `shift_right_click_*`, `middle_click_*`, `drop_click_*`, `number_key_*` | `_commands` / `_requirement`; specific click wins over `click_commands` |

## Actions

`[player] cmd` · `[console] cmd` · `[op] cmd` (off) · `[chat] msg` · `[message] text` · `[broadcast] text` ·
`[actionbar] text -d:5s` · `[title] title;subtitle -in:10 -stay:2s -out:10` · `[sound] key -v:1 -p:1.5 -s:ui` ·
`[bossbar] text -c:red -o:10 -p:0.5 -d:10s -countdown -id:x` · `[bossbar_hide] [id]` ·
`[effect] speed -d:30s -a:1` · `[remove_effect] type|all` · `[open] menu args...` · `[back]` · `[close]` ·
`[refresh]` · `[page] next|prev|first|last|N` · `[connect] server` · `[give_money] n` / `[take_money] n` ·
`[set_state] key=value` · `[particle] flame -c:10 -s:0.3 -self` · `[particle_animation] claudelib:ban -follow` · `[yourplugin:key] args`. Display actions take `-all`, `-world`, `-perm:<node>`.
Flags: `-name:value`, `-switch`, `-t:"two words"`, `\-x` literal; durations `40`, `2s`, `500ms`, `1m`.
Modifiers: `<delay=20>`/`<delay=2s>`, `<chance=0-100>`. Full table: `docs/ACTIONS.md`.

## Requirements

`has permission` · `string equals` · `string equals ignorecase` · `string contains` ·
`regex matches` · `==` `!=` `>` `>=` `<` `<=` (`input`/`output`) · `has item` · `has exp` ·
`has money` · `is near` · `cooldown` (`key`, `ticks`) · `has next page` · `has previous page` ·
`yourplugin:type`. Prefix any type with `!` to invert. Block keys: `requirements`,
`minimum_requirements`, `stop_at_success`, `deny_commands`; entry keys: `type`, `optional`,
`success_commands`, `deny_commands` + type-specific keys.

## Placeholders

`{player}` `{player_uuid}` `{player_displayname}` `{player_world}` `{menu_id}` `{page}` `{max_page}`
`{arg:name}` `{state:key}` `{ctx:key}` `{item:field}` `{yourplugin:key}` and PlaceholderAPI `%...%`.
Order: built-in → custom → PAPI → colour parsing. Player-controlled values are escaped
(no tag injection; `;`, newlines, leading `/` stripped in command actions; `[console]`/`[op]` need one-word values or `{arg:msg...}`). For plugin-controlled
formatted text (kit names from config) register `PlaceholderProvider.trusted((ctx, key) -> ...)`:
its values keep their colours (MiniMessage or legacy `&`). `{item:field}` keeps colours but no `<click>`/`<hover>`.

## Common mistakes
1. **Missing `depend: [ClaudeLib]`** → `ClaudeLib.api()` throws `IllegalStateException`.
2. **Bare ids for other plugins' menus** — `[open] kits` tries *your* namespace, then a unique `kits` in any plugin; if several plugins have it, use `[open] otherplugin:kits`.
3. **Requirement entries not under `requirements:`** — a block is `{ requirements: { name: { type: ... } } }`.
4. **Priority backwards** — *lower* number wins. Fillers should have a *high* number (e.g. 100).
5. **Expecting `view_requirement` deny actions to run** — they never do. **Payment after the goods** — put `[take_money]` first: its failure stops the list.
6. **Opening/closing inventories yourself in a click handler** — use `ctx.run("[open] x")` or `ctx.session().close()`.
7. **Modifying `session.inventory()` directly** — it is re-rendered; use state + `refresh()`.
8. **Registering actions after loading menus** — built-in typos (`[mesage]`) are errors. Register extensions *before* `loadDirectory`.
9. **Blocking I/O in an `ItemSource` or placeholder** — they run on the main thread every render.
10. **`[op]`** is disabled unless `allow-op-action: true` in `plugins/ClaudeLib/config.yml`.
11. **Text that looks like a flag** — `[message] -all done` treats `-all` as a flag; write `\-all`.
12. **Raw `CommandExecutor`s / `plugin.yml` commands** — use `ClaudeCommand` so every plugin handles commands the same way.

## Verify your work
- `/claudelib validate yourplugin:menu` or `/claudelib validate YourPlugin/menus/x.yml` — every
  error/warning with `file:line path: message (hint)`.
- `/claudelib dump-registry` → `plugins/ClaudeLib/registry.json`: all actions, requirement types,
  placeholders, item sources, menus, commands and YAML keys currently registered.
- `/claudelib open yourplugin:menu [player] [args...]`, `/claudelib debug <player>`, `/claudelib reload [plugin]`;
  offline: validate YAML against `schema/menu.schema.json` (add the `yaml-language-server` comment).
