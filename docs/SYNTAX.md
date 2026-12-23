# ClaudeLib menu syntax

Menus live in the owning plugin's folder, by convention `plugins/<Plugin>/menus/*.yml`, loaded with
`ClaudeLib.api().menus().loadDirectory(plugin, path)` (recursive). The file name without `.yml`
(lower-cased, other characters → `_`) is the menu id unless `id:` is set. The full id is
`<plugin namespace>:<id>`, where the namespace is the plugin name in lower case.

```yaml
id: shop          # [open] shop  — without it, shop_menu.yml would be opened as [open] shop_menu
```

`[open] <id>` and `/claudelib open <id>` look up a bare id in the current plugin first, then as the
only menu with that id across all plugins. If two plugins share the id, use `plugin:id`.

The JSON Schema [`schema/menu.schema.json`](../schema/menu.schema.json) lists exactly the keys the
parser accepts (a unit test keeps them in sync). Add this first line for IDE validation:

```yaml
# yaml-language-server: $schema=https://raw.githubusercontent.com/4iterokk/ClaudeLib/master/schema/menu.schema.json
```

A commented menu that uses every key below is shipped as
[`claudelib-example/.../menus/showcase.yml`](../claudelib-example/src/main/resources/menus/showcase.yml)
(plus [`showcase_hopper.yml`](../claudelib-example/src/main/resources/menus/showcase_hopper.yml));
a test keeps it free of errors and warnings.

## Error handling

Loading never throws. Every problem is a `ConfigError` printed as
`SEVERITY file:line path: message (hint)`, e.g.

```
ERROR kits.yml:31 items.vip_kit.material: Unknown material 'DIAMOND_SWORDD' (did you mean 'DIAMOND_SWORD'?)
WARNING kits.yml:4 update_intervl: Unknown key 'update_intervl' (ignored) (did you mean 'update_interval'?)
```

- A bad **item** (unknown material, bad slot, unknown action, ...) skips that item.
- A bad **menu-level** key (size, title, open requirement, pagination, ...) prevents the menu from
  being registered.
- Unknown keys are warnings. Unknown *namespaced* actions/requirement types (`plugin:key`) are
  warnings too: the other plugin may register them later; they are resolved when used.

## Menu-level keys

| Key | Type | Default | Description |
|---|---|---|---|
| `id` | string | file name | `[a-z0-9_-]+`, unique per plugin |
| `menu_title` | text | **required** | Placeholders are resolved per viewer. When the resolved title changes (e.g. `{page}`), the inventory is reopened with the new title. |
| `size` | int | `27` | 9..54, multiple of 9. Ignored for non-chest types. |
| `rows` | int | `3` | 1..6. Mutually exclusive with `size`. |
| `inventory_type` | enum | `CHEST` | `CHEST`, `HOPPER`, `DISPENSER`, `DROPPER`, `BARREL`, `SHULKER_BOX` |
| `text_format` | enum | config `default-text-format` | `auto`, `minimessage`, `legacy` |
| `open_command` | text or list | — | Commands that open the menu, registered at runtime (`/kits`). If taken, `/<namespace>:<name>` still works. |
| `register_command` | bool | `true` if `open_command` set | Set `false` to declare but not register. |
| `args` | list | — | Named command arguments: `/kits <target>` → `{arg:target}`. The last arg receives all remaining words. |
| `args_usage_message` | text | generic | Sent when fewer args than declared are given. |
| `update_interval` | int (ticks) | `0` | Re-renders items with `update: true` every N ticks. |
| `open_requirement` | requirement block | — | Must pass to open. Its deny actions run on failure (no session exists yet). |
| `open_commands` | action list | — | Run after the menu opened. |
| `close_commands` | action list | — | Run when the player closes the menu (not when switching to another menu, reloading or quitting). |
| `open_sound` | text | — | `"<key> [volume] [pitch]"`, e.g. `"minecraft:block.chest.open 1 1"` |
| `pagination` | block | — | See [Pagination](#pagination). |
| `animation` | block | — | Optional opening animation. See [Animation](#animation). |
| `items` | map | — | Item key → item definition. |

## Item keys

| Key | Type | Description |
|---|---|---|
| `material` | text | **Required.** A Bukkit material (`STONE`, `minecraft:stone`), or a special: `head-<name or {player}>`, `basehead-<base64 texture>`, `placeholder-<%papi_or_{placeholder}%>` (resolves to a material name per viewer), `source` (pagination entry template). `AIR` renders an empty slot. |
| `slot` | int or text | `13` or `"10-16"` |
| `slots` | list or text | `[0-8, 17, "36-44"]` or `"0-8,17"`. `slot` and `slots` may be combined. |
| `priority` | int | Default `0`. **Lower number = higher priority.** For each slot the items are tried in priority order; the first whose `view_requirement` passes is shown. Equal priority: the item declared later wins. |
| `update` | bool | Re-render on `update_interval`. |
| `amount` | int | 1..99 |
| `dynamic_amount` | text | Placeholder text resolving to a number (clamped 1..99). |
| `display_name` | text | Italic is disabled unless the text sets it. |
| `lore` | list or text | One component per line. A line whose placeholder resolves to text with newlines expands into several lines. |
| `enchantments` | list | `key:level` (`sharpness:5`, `minecraft:sharpness:5`). Unsafe levels allowed. |
| `item_flags` | list | Bukkit `ItemFlag` names or `ALL`. |
| `unbreakable` | bool | |
| `glow` | bool | Enchantment glint override. |
| `hide_tooltip` | bool | Hides the tooltip entirely. |
| `tooltip_style` | key | 1.21.4 tooltip style (`namespace:key`). |
| `custom_model_data` | int | |
| `item_model` | key | 1.21.4 item model (`namespace:key`). |
| `skull_owner` | text | Player name, UUID, `texture:<base64>` or `url:<textures.minecraft.net url or hash>`. Placeholders allowed. Online players resolve instantly; offline names are fetched asynchronously and cached. |
| `color` | text | `#RRGGBB` or `r,g,b` — leather armor and potions. |
| `potion_effects` | list | `type;duration_ticks;amplifier`, e.g. `speed;200;1`. |
| `banner_patterns` | list | `COLOR:PATTERN`, e.g. `RED:STRIPE_TOP`. |
| `trim` | text | `material:pattern`, e.g. `gold:sentry`. |
| `nbt_pdc` | map | `namespace:key: value` stored as PDC strings (placeholders allowed). |
| `view_requirement` | block | Decides visibility. Its success/deny actions never run. Checked again on click: if the slot should now show something else, the menu re-renders and the click does nothing. |
| `click_requirement` | block | Checked before any click handler of this item. |
| `click_commands` | action list | Runs for any click without a more specific handler. |
| `<kind>_commands` | action list | Kinds: `left_click`, `right_click`, `shift_left_click`, `shift_right_click`, `middle_click`, `drop_click`, `number_key`. A specific kind with actions wins over `click_commands`. |
| `<kind>_requirement` | block | Checked (after `click_requirement`) for clicks of that kind. |

Click order: `MenuClickEvent` → `click_requirement` → `<kind>_requirement` → actions of the
specific kind (or `click_commands`) → pagination entry `onClick` (Java).

## Requirement blocks

```yaml
view_requirement:              # also click_requirement, open_requirement, <kind>_requirement
  minimum_requirements: 1      # optional; default: every non-optional entry must pass
  stop_at_success: false       # with minimum: stop once reached
  requirements:
    vip:                       # entry name (free text)
      type: has permission     # see REQUIREMENTS.md; prefix ! to invert
      permission: shop.vip     # type-specific keys
      optional: false          # an optional entry may fail without failing the block
      success_commands: []     # run when this entry passes (not for view requirements)
      deny_commands: []        # run when this entry fails (not for view requirements)
  deny_commands:               # run when the whole block fails (not for view requirements)
    - "[message] <red>VIP only"
```

## Action lines

Used in `click_commands`, `left_click_commands` / `right_click_commands` / …, `open_commands`,
`close_commands`, and `success_commands` / `deny_commands` of requirements. Format:
`"<modifiers> [type] arguments -flag:value -switch"`.

| Action | Usage | Effect |
|---|---|---|
| `[player]` | `[player] spawn` | Run a command as the player (no leading `/`) |
| `[console]` | `[console] give {player} diamond 1` | Run a command as console |
| `[op]` | `[op] fly` | Run as the player with temporary op — **disabled by default** (`allow-op-action`) |
| `[chat]` | `[chat] Hello!` | The player says it in chat |
| `[message]` | `[message] <green>Hello {player}` | Chat message to the player (`-all`, `-world`, `-perm:x`) |
| `[broadcast]` | `[broadcast] <gold>{player} opened kits` | Chat message to everyone (`-world`, `-perm:x`) |
| `[actionbar]` | `[actionbar] <red>Cooldown -d:5s` | Action bar message; `-d` keeps it visible |
| `[title]` | `[title] <gold>Title;<gray>Subtitle -in:10 -stay:2s -out:10` | Title + subtitle (old form `title;sub;10;40;10` works) |
| `[sound]` | `[sound] entity.player.levelup -v:1 -p:1.5 -s:ui` | Play a sound: key [volume] [pitch], `-volume`/`-v`, `-pitch`/`-p`, `-source`/`-s` |
| `[bossbar]` | `[bossbar] <red>Boss -c:red -o:10 -p:1 -d:30s -countdown -id:boss` | Timed boss bar |
| `[bossbar_hide]` | `[bossbar_hide] boss` | Hide a boss bar (all without an id) |
| `[effect]` | `[effect] speed -d:30s -a:1 -hide-particles` | Give a potion effect |
| `[remove_effect]` | `[remove_effect] speed` | Remove an effect (`all` for every effect) |
| `[open]` | `[open] stats {player}` | Open a menu by its `id:` (or file name) or `plugin:id`, with args |
| `[back]` | `[back]` | Reopen the previous menu from history |
| `[close]` | `[close]` | Close the menu |
| `[refresh]` | `[refresh]` | Re-render the menu |
| `[page]` | `[page] next` | Pagination: `next`, `prev`, `first`, `last` or a number |
| `[connect]` | `[connect] lobby` | BungeeCord/Velocity server switch |
| `[give_money]` | `[give_money] 100` | Deposit money (Vault) |
| `[take_money]` | `[take_money] 100` | Withdraw money (Vault) |
| `[set_state]` | `[set_state] tab=2` | Session variable, read as `{state:tab}`; empty value removes it |

**Flags**: `-name:value` (or `-name=value`, `-alias:value`), bare `-switch`, quoted `-sub:"two words"`;
`\-x` is literal text. Durations: `40` (ticks), `2s`, `500ms`, `1m`. Display actions accept `-all`
(every online player), `-world` (same world) and `-perm:<permission>`. Bad literal flag values are
load errors; unknown flags are warnings with a "did you mean" hint.

**Modifiers** (before the type, combinable): `<delay=20>` (or `<delay=2s>`) runs later, `<chance=50>` runs
with N % probability — e.g. `"<delay=40> <chance=10> [message] <gold>Lucky!"`.

**Custom actions** registered by other plugins are namespaced: `[claudeduels:queue] ranked`.
Run `/claudelib dump-registry` to list every registered action. Full reference: [ACTIONS.md](ACTIONS.md).
A single string is accepted where a list is expected.

## Text

All text (titles, names, lore, messages, `messages.yml`) supports these colour formats:

| Format | Example |
|---|---|
| MiniMessage | `<red>`, `<bold>`, `<gradient:#ff5555:#ffaa00>`, `<rainbow>`, `<#0098FF>` |
| Legacy codes (`&` or `§`) | `&a`, `&l`, `&o`, `&r`, `§c` |
| Hex | `&#0098FF`, `§#0098FF` |
| Bukkit hex | `§x§0§0§9§8§F§F`, `&x&0&0&9&8&F&F` |

- `text_format: auto` (default) accepts **all formats mixed** in one string:
  `"&#0098FFBlue &lbold <gradient:red:gold>gradient</gradient>"`. A legacy colour ends the legacy
  decorations before it (like vanilla) but never closes MiniMessage tags.
- `text_format: minimessage` — MiniMessage only (`&a` stays literal).
  `text_format: legacy` — legacy/hex codes only (`<` stays literal).
- Parsed text is cached, so static and `update: true` items cost almost nothing to re-render.
  Plugins can use the same parser via `ClaudeLib.api().colors()` (see AGENT_GUIDE.md, recipe 7).
- Names and lore are not italic unless the text says so.

## Placeholders

| Placeholder | Value |
|---|---|
| `{player}` `{player_uuid}` `{player_displayname}` `{player_world}` | viewer |
| `{menu_id}` | `plugin:id` |
| `{page}` `{max_page}` | 1-based pagination |
| `{arg:<name>}` | command / `[open]` / `MenuContext` args (empty if missing) |
| `{state:<key>}` | session variable set by `[set_state]` (empty if missing) |
| `{ctx:<key>}` | `String.valueOf` of a Java `MenuContext` value |
| `{item:<field>}` | field of the pagination entry being rendered/clicked; may carry colours, see below |
| `{<namespace>:<key>}` | custom provider registered by a plugin |
| `%...%` | PlaceholderAPI, if installed |

Resolution order: built-in → custom providers → PlaceholderAPI → text parsing. Values of `{player}`,
`{arg:*}`, `{state:*}`, `{ctx:*}` and custom providers are escaped before MiniMessage parsing, so a
player cannot inject tags, unless the provider is registered with `PlaceholderProvider.trusted(...)`
(plugin-controlled formatted text such as kit names; legacy/hex codes in it are converted).
`{item:*}` values keep colours, decorations, gradients and fonts; other tags (`<click>`, `<hover>`, `<lang>`...) are shown
as text, because names of shops, clans or auctions often come from players. Write such tags in the menu itself.
PlaceholderAPI values keep their legacy/hex colours (but cannot inject MiniMessage tags). In command actions (`[console]`, `[player]`, ...) every substituted value loses `;`, newlines and leading `/`; in `[console]` and `[op]` it must also be a single word, unless written as `{arg:message...}` (see [ACTIONS.md](ACTIONS.md#argument-handling)).
All placeholders are resolved in one pass: a value that looks like a placeholder is not resolved again. Built-in
placeholders may be used inside PlaceholderAPI parameters: `%statistic_kill_entity_{arg:mob}%`.
Unknown placeholders are left as written.

## Pagination

```yaml
pagination:
  slots: "10-16,19-25,28-34"   # filled in order with entries of the current page
  source: myplugin:kits         # an ItemSource registered via the Java API
  empty_item:                   # optional: shown in unused pagination slots
    material: GRAY_DYE
    display_name: " "
items:
  entry:
    material: source            # optional template applied on top of every entry
    display_name: "<aqua>{item:name}"
    lore: ["<gray>Price: {item:price}"]
    click_commands: ["[message] You picked {item:name}"]
```

Pagination slots show entries first; slots without an entry show `empty_item` if set, otherwise
regular items. `[page] next|prev|first|last|N` changes the page; `has next page` /
`has previous page` requirements hide arrows.

## Animation

Optional. Decides which slots appear on which tick after the menu opens. Menus without
`animation:` open exactly as before.

```yaml
menu_title: "<gold>Rewards"
rows: 3
animation:
  frames:                       # tick after opening -> slots that appear on that tick
    0: [13]                     # tick 0 = immediately
    2: "12,14"
    4: [11, 15]
    6: [10-16]                  # already shown slots are skipped (earliest tick wins, with a warning)
  sound: "minecraft:block.note_block.hat 1 2"         # optional, on every frame
  finish_sound: "minecraft:entity.player.levelup 1 1" # optional, after the last frame
  placeholder:                  # optional: shown in slots that did not appear yet (default: empty)
    material: BLACK_STAINED_GLASS_PANE
    display_name: " "
  skip_on_click: true           # default true: a click shows everything at once (the click is consumed)
  finish_commands:              # optional actions after the last frame (also after a skip)
    - "[set_state] ready=yes"
items:
  reward:
    material: CHEST
    slots: [10-16]
    display_name: "<yellow>Reward"
```

| Key | Type | Default | Description |
|---|---|---|---|
| `frames` | map tick → slots | **required** | Ticks are `>= 0` (20 ticks = 1 s). Slots use the same syntax as `slots`. Slots not in any frame are shown at once. |
| `sound` | text | — | `"<key> [volume] [pitch]"`, played on every frame that shows slots. |
| `finish_sound` | text | — | Played when the last frame is shown. |
| `placeholder` | item | — | Item shown in waiting slots. Not clickable. |
| `skip_on_click` | bool | `true` | A click in the menu finishes the animation instead of clicking an item. With `false`, waiting slots simply ignore clicks. |
| `finish_commands` | action list | — | Run once the animation ends (not when the menu is closed first). |

- Waiting slots are never clickable and are not touched by `update_interval` or `[refresh]`.
- Animated slots can hold regular items, pagination entries or `empty_item`s; whatever the slot
  would show appears on its tick.
- The animation plays on every open, including `[back]` and page-independent reopens; page changes
  and title changes do not restart it.
- A broken `animation:` block never stops the menu from loading: bad frames are reported by
  `/claudelib validate` and skipped; with no valid frame the menu opens without animation.
- Java: `Menu.builder(...).animation(MenuAnimation.builder().frame(0, 13).frame(2, "12,14").build())`;
  at runtime `MenuSession#isAnimating()` / `#skipAnimation()`.

## Sessions, history and reload

- Opening a menu while another is open switches to it and pushes the previous one (menu, args,
  page, state) onto a history stack (max 16). `[back]` returns to it; with no history `[back]` closes.
- Opening or closing from inside a click handler is deferred to the next tick.
- `/claudelib reload [plugin]` re-parses the plugin's menu directories asynchronously, swaps them in
  on the main thread and — with `reopen-on-reload: true` — reopens the menus players had open.
  Menus built in Java are kept.
