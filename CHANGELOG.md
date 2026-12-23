# Changelog

All notable changes to ClaudeLib. The public API (`claudelib-api`) follows semantic versioning:
breaking API changes require a major version bump and an entry here.

## 2.2.1

Security release: ordinary players could abuse some menu configurations. Updating is recommended.

### Fixed
- **Placeholder injection:** values (`{arg:x}`, display names, `{state:x}`...) are no longer scanned for
  PlaceholderAPI placeholders. `[title] -subtitle:` no longer parses its value as a template.
- **Console argument injection:** in `[console]` and `[op]` a value must be one word and not a selector.
  `[open] menu {arg:a} 100` keeps every value in its own argument.
- **Unpaid goods:** a failed `[take_money]` / `[give_money]` stops the rest of the action list, and an item whose
  `view_requirement` no longer passes cannot be clicked (the menu re-renders).
- **Amounts:** `[take_money]`, `[give_money]` and `has money` reject negative, infinite and non-numeric amounts.
- **Cooldowns:** the `cooldown` requirement is no longer reset by reconnecting.
- **Remote hologram clicks:** `PACKET` holograms only accept clicks within interaction range of players who see them.
- **Head lookups:** offline `skull_owner` / `head-` names are looked up by at most 2 threads, 100 at once and then one per
  second, and the caches are bounded. Names that were not found are tried again after 10 minutes instead of never.
- **Tag injection:** `{item:field}` values can no longer add `<click>`, `<hover>` and similar tags, and two neighbouring
  values cannot form a tag together (`{arg:a}{arg:b}`).

### Behaviour changes to check in your menus
- Free text in a console command needs `...`: `[console] mail send {player} {arg:message...}`. Without it a value with
  spaces (or an empty one) is refused with a warning. PlaceholderAPI values with spaces are always refused there.
- A PlaceholderAPI placeholder stored in a value (for example in an `{item:field}`) is shown as text. Write it in the menu.
- `view_requirement` is tested on click too, so do not put a `cooldown` in it.
- `{item:field}` shows tags other than colours, decorations, gradients and fonts as text (`<lang:...>` too).

## 2.2

### Added
- **Item builders** `ClaudeLib.api().itemBuilders()`: `of(Material)`, `of(ItemStack)`, `of(ItemTemplate)` and
  `fromConfig(section, fallback)` return a fluent `ItemBuilder` (name, lore, glow, enchantments, flags, model,
  colour, skull, PDC, meta editors, PlaceholderAPI viewer, `copy()`, `build()`). Restores the API of the
  unreleased 1.10 build, so plugins compiled against it (e.g. DCTrap) link again. See `docs/ITEMS.md`.

### Compatibility
- `ClaudeLibApi` gained `itemBuilders()` (implemented by ClaudeLib; consumers do not implement this interface).

## 2.1

### Added
- Hologram **update range**: `HologramDefinition.Builder.updateRange(blocks)` / `HologramSettings.updateRange`.
  Timed refreshes (`updateInterval`) only reach players within that many blocks; 0 = no limit (default).
  `PACKET` filters per viewer; `ARMOR_STAND` and `DISPLAY` skip the refresh while nobody is in range.
- Per-line **height**: `HologramLine.text(text, height)` / `HologramLine.item(item, height)` and
  `HologramLine.height()`; `0` = `lineSpacing` / `itemLineHeight` from the settings. Changing only a line's
  height via `setLines` respawns the hologram so the lines below move.

### Compatibility
- `HologramSettings` gained the `updateRange` component; the 2.0 canonical constructor is kept as an extra
  constructor (`updateRange = 0`), so plugins compiled against 2.0 keep working.
- `HologramLine.Text` / `HologramLine.Item` gained the `height` component; the one-argument constructors stay.

## 2.0

### Added
- **Command API** `ClaudeLib.api().commands()` / `ClaudeCommand.builder(plugin, name)`: one command style for
  all plugins. Subcommands (`ClaudeCommand.sub`), aliases, permissions (inherited from parents), sender types
  (`playerOnly`/`consoleOnly`), typed `Argument`s (`string`, `greedyString`, `integer`, `decimal`, `bool`,
  `player`, `offlinePlayer`, `world`, `material`, `choice`, `enumOf`, custom `ArgumentType`s) with optional
  values and defaults, trailing flags (`Flag.of("silent")` → `-silent`, `Flag.value("days", type)` → `-days:7`,
  aliases and permissions), generated help/usage, tab completion, per-player cooldowns, `CommandException`.
- Registered dynamically via the CommandMap (no `plugin.yml` entry), removed when the owning plugin disables.
- `command-*` messages in `messages.yml` (added to existing files automatically); `registry.json` lists `commands`.
- The example plugin's `/example` command now uses `ClaudeCommand` (`/example ban <target> [reason] -silent`); new `/exwarp <warp>` shows a custom argument type.
- `claudelib-api` is published through JitPack: `com.github.4iterokk:ClaudeLib:v2.0`
  (repository `https://jitpack.io`). Versions now go `1.9` → `2.0` (the minor number stops at 9).

### Compatibility
- `ClaudeLibApi` gained `commands()` (implemented by ClaudeLib; consumers do not implement this interface).

## 1.9

### Added
- **File updater** `ClaudeLib.api().files()`: `update(plugin, "config.yml")` creates a file from the jar
  resource or adds keys (with comments) that are missing on disk, keeping user values, comments and key
  order. `UpdateOptions` (`ignore` user-managed sections, `removeObsolete`, `backup` to `<file>.bak`,
  `versionKey`) and `UpdateResult` (`CREATED`/`UPDATED`/`UP_TO_DATE`/`FAILED`, added/removed paths).
- ClaudeLib's own `config.yml` and `messages.yml` are updated automatically on start and `/claudelib reload`.

### Compatibility
- `ClaudeLibApi` gained `files()` (implemented by ClaudeLib; consumers do not implement this interface).

## 1.7

### Added
- **Particle API** `ClaudeLib.api().particles()`: immutable `ParticleEffect` (dust, transitions, block, item,
  directional, long distance), precomputed `Shape`s (line, circle, arc, disc, sphere, helix, polygon, star, cube,
  cross, heart, lightning, path + transforms/portions) and tick-based `ParticleAnimation`s (stages, loop, interval,
  view distance, sounds) played at a location or following an entity, with `ParticleTask` (`cancel`, `whenDone`).
- Two backends: `BUKKIT` (main thread) and `PACKET` (packetevents; frames computed and sent **async**, batched
  flush per viewer, skipped without viewers). `AUTO` (default) picks `PACKET` when available.
- `ParticlePresets`: `ban`, `kick`, `freeze`, `celebrate`, `teleport`, `aura`, also registered as
  `claudelib:<name>`; named animations via `particles().register(plugin, id, animation)`.
- Actions `[particle]` and `[particle_animation]`; `registry.json` lists `particle_animations` and `particle_backends`.

### Compatibility
- `ClaudeLibApi` gained `particles()` (implemented by ClaudeLib; consumers do not implement this interface).

## 1.6

### Added
- **Hologram API** `ClaudeLib.api().holograms()` / `Hologram.builder(plugin, id)` with three backends
  chosen per hologram: `ARMOR_STAND` (legacy marker armor stands), `DISPLAY` (text/item display entities)
  and `PACKET` (client-side via packetevents 2.14+, per-viewer `{player}` and PlaceholderAPI).
- Text and item lines, live `setLine`/`addLine`/`removeLine`/`teleport`/`refresh`, per-player
  `show`/`hide`, `visibleByDefault`, `updateInterval`, display settings (billboard, background, shadow,
  see-through, scale, alignment), click handlers and action lines (`{arg:hologram}`, `{arg:line}`, `{arg:click}`).
- Holograms are removed when their plugin disables; `registry.json` lists holograms and available types.
- `packetevents` added to `softdepend` (optional; only needed for `PACKET`).

### Compatibility
- `ClaudeLibApi` gained `holograms()` (implemented by ClaudeLib; consumers do not implement this interface).

## 1.5

### Added
- **Colorizer API** `ClaudeLib.api().colors()`: `colorize` (optionally with PlaceholderAPI for a player),
  `colorizeItem` / `colorizeLore` (no italics), `toMiniMessage`, `legacy` (`§x` hex output), `strip`.
- All formats mixed in one string everywhere (menus, actions, `messages.yml`): MiniMessage, `&a`/`§a`,
  `&#0098FF`/`§#0098FF`, `§x§0§0§9§8§F§F`, `&x&0&0&9&8&F&F`, `<#0098FF>`.
- Single-pass legacy → MiniMessage converter (no regex, no serializer round-trip) and bounded caches
  for converted and parsed text; cleared on `/claudelib reload`.

### Changed
- `text_format: auto` no longer switches to "MiniMessage only" when a string contains a `<tag>`:
  legacy codes are converted in mixed text too. `legacy` still treats `<` literally.

### Compatibility
- `ClaudeLibApi` gained `colors()` (implemented by ClaudeLib; consumers do not implement this interface).

## 1.4

### Added
- **Menu animations** (optional `animation:` block): `frames` map ticks after opening to the slots
  that appear on that tick; `sound`, `finish_sound`, `placeholder` item for waiting slots,
  `skip_on_click` (default `true`) and `finish_commands`. Driven by the core `AnimationEngine`
  (one shared timer, only while something animates). Waiting slots are never clickable.
- API: `MenuAnimation` (+ builder), `MenuDefinition#animation()` / `#withAnimation(...)`,
  `Menu.Builder#animation(...)`, `MenuSession#isAnimating()` / `#skipAnimation()`.

### Compatibility
- Menus without `animation:` behave exactly as before. The previous 18-argument
  `MenuDefinition` constructor is kept; `MenuSession` gained only default methods.
- A broken `animation:` block is reported and skipped; it never prevents the menu from loading.

## 1.3

### Added
- **Action flags**: `-name:value`, `-alias:value`, `-switch`, quoted values, `\-` escape, durations
  (`40`, `2s`, `500ms`, `1m`). Flags are split off before placeholder resolution (no injection),
  literal values are type-checked at load time, unknown flags are warnings with "did you mean".
- `ActionType` / `ActionFlag` / `ActionArgs`: register actions with declared, typed flags via
  `ActionRegistry#register(Plugin, ActionType)`; read them with `ActionContext#args()`.
- `ActionContext#text(String)`: format text (placeholders + MiniMessage/legacy) for the viewer.
- `ActionScript` and `ActionRegistry#compile(...)` / `#run(...)`: run action lines outside menus,
  from any thread, with `MenuContext` data. `ActionRegistry#type(key)` exposes registered types.
- New actions: `[bossbar]`, `[bossbar_hide]`, `[effect]`, `[remove_effect]`, `[chat]`.
- Flags on built-ins: `[sound] -v -p -s`, `[title] -in -stay -out -sub`, `[actionbar] -d`,
  receivers `-all` / `-world` / `-perm:` on display actions, `[broadcast] -world -perm:`.
- `<delay=...>` accepts durations (`<delay=2s>`).
- `/claudelib dump-registry` lists action descriptions and flags.

### Changed
- `[title]` splits `title;subtitle` before resolving placeholders, so a `;` in a player value no
  longer shifts the parts.
- Text in display actions that looks like a declared flag (`-all`) is now read as a flag; write `\-all`.

## 1.2

### Added
- `PlaceholderProvider.trusted()` / `PlaceholderProvider.trusted(provider)`: opt-in for providers that
  return plugin-controlled formatted text (e.g. kit names from config). Trusted values are not escaped;
  legacy `&` codes in them are converted to MiniMessage. Command actions still sanitize them.
- `{item:<field>}` values with legacy `&` codes are converted to MiniMessage as well.

## [Unreleased] — 1.0.0

### Added
- `claudelib-api`: `ClaudeLib.api()`, `MenuService`, `MenuDefinition`/`MenuItemDefinition`,
  `Menu`/`MenuItem` builders, `ItemTemplate`, `MenuContext`/`ContextKey`, `MenuSession`,
  action / requirement / placeholder / item source registries, `MenuOpenEvent`, `MenuClickEvent`,
  `MenuCloseEvent`, `MenuReloadEvent`.
- YAML parser with line numbers, YAML paths, "did you mean" hints; never throws on bad input.
- Built-in actions: player, console, op (off by default), message, broadcast, actionbar, title,
  sound, open, back, close, refresh, page, connect, give_money, take_money, set_state;
  `<delay=>` and `<chance=>` modifiers.
- Built-in requirements: has permission, string equals (ignorecase), string contains, regex matches,
  numeric comparisons, has item, has exp, has money, is near, cooldown, has next/previous page; `!` inversion.
- Text pipeline: built-in placeholders, custom providers, PlaceholderAPI, MiniMessage/legacy, escaping.
- Pagination with `ItemSource`, `material: source` entry templates, `empty_item`.
- `update_interval`, `[back]` history, dynamic `open_command` registration, title refresh.
- Safety: all clicks/drags cancelled, PDC marker + purge, deferred open/close in click handlers,
  global click cooldown, sessions closed on plugin disable.
- Commands: `/claudelib reload|open|list|validate|dump-registry|debug`.
- JSON Schema, docs (agent guide, syntax, actions, requirements, recipes), `llms.txt`, example plugin
  with compiled doc snippets.
