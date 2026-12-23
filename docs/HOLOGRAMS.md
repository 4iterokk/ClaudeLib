# Holograms

ClaudeLib holograms: one API, three backends chosen per hologram in code. Obtain the service with
`ClaudeLib.api().holograms()` or start with `Hologram.builder(plugin, id)`. Java API only (no YAML yet).

## Types

| `HologramType` | How | Text | Needs | Use when |
|---|---|---|---|---|
| `ARMOR_STAND` | real invisible marker armor stands (custom names) + floating item entities | same for everyone | — | legacy look, maximum compatibility |
| `DISPLAY` (default) | real `TextDisplay` / `ItemDisplay` entities | same for everyone | — | nice rendering: billboard, background, shadow, scale, alignment |
| `PACKET` | client-side display entities sent with packetevents; nothing on the server | **per viewer** | `packetevents` plugin | per-player text, many holograms, zero server entities |

- Real-entity holograms (`ARMOR_STAND`, `DISPLAY`) are **not saved** to the world (non-persistent, PDC
  marker `claudelib:hologram`); when their chunk unloads they vanish and come back once it loads.
- `PACKET` sends the hologram to players in the same world within `viewDistance` (checked every 10 ticks)
  and re-sends it after world changes and respawns.
- Check `holograms().isAvailable(HologramType.PACKET)` before using `PACKET`, otherwise `spawn` throws
  `HologramUnavailableException`. Add `softdepend: [packetevents]` to your `plugin.yml` so packetevents
  enables first.

## Create

<!-- snippet:hologram-basic -->
```java
HologramService holograms = ClaudeLib.api().holograms();

// Legacy armor stands: works everywhere, text is the same for every player.
Hologram legacy = Hologram.builder(this, "legacy")
        .type(HologramType.ARMOR_STAND)
        .location(at)
        .lines("&6&lArmor stand", "&7Online: %server_online%")
        .item(new ItemStack(Material.GOLD_INGOT))
        .updateInterval(40)                      // re-resolve placeholders every 2s
        .spawn();

// Display entities: billboard, background, shadow, scale.
Hologram display = Hologram.builder(this, "display")
        .type(HologramType.DISPLAY)
        .location(at.clone().add(3, 0, 0))
        .line("<gradient:#ff5555:#ffaa00>Display entities")
        .item(new ItemStack(Material.DIAMOND))
        .background(Color.fromARGB(96, 0, 0, 0))
        .billboard(Display.Billboard.VERTICAL)
        .shadow(true)
        .spawn();

// Packet-based (packetevents plugin): nothing on the server, text per viewer.
if (holograms.isAvailable(HologramType.PACKET)) {
    Hologram.builder(this, "packet")
            .type(HologramType.PACKET)
            .location(at.clone().add(6, 0, 0))
            .lines("<aqua>Packet hologram", "<gray>Hello <white>{player}</white>!")
            .viewDistance(32)
            .spawn();
}
```

The location is the **top** line; lines go downwards (`lineSpacing`, `itemLineHeight`, or a line's own height:
`HologramLine.text("…", 0.5)`, `HologramLine.item(stack, 0.8)`; `0` = default). Spawning an id
that already exists for your plugin replaces the old hologram. Holograms are removed automatically when
your plugin disables — spawn them again in `onEnable`.

## Clicks

<!-- snippet:hologram-click -->
```java
Hologram.builder(this, "clickable")
        .type(HologramType.DISPLAY)
        .location(at.clone().add(0, 0, 3))
        .lines("<green>Click me!", "<gray>clicked 0 times")
        .onClick(click -> {
            int count = clicks.merge(click.player().getUniqueId(), 1, Integer::sum);
            click.hologram().setLine(1, "<gray>clicked " + count + " times");
            if (click.kind() == ClickKind.SHIFT_RIGHT) {
                click.hologram().hide(click.player());   // per-player visibility
            }
        })
        .actions("[sound] ui.button.click", "[actionbar] <green>Line {arg:line}, {arg:click} click")
        .spawn();
```

`onClick` runs first, then `actions(...)` (any action line, see [ACTIONS.md](ACTIONS.md)) with
`{arg:hologram}`, `{arg:line}` (index) and `{arg:click}` (`left`, `right`, `shift_left`, `shift_right`).
Each line gets an invisible click box (`Interaction` entity, or a client-side one for `PACKET`) of
`clickWidth` × line height; only holograms with a handler or actions get click boxes. The global
`click-cooldown-ticks` from `config.yml` applies. `PACKET` clicks from beyond the player's interaction range (+3 blocks, like
vanilla) are ignored.

## Update, move, remove

<!-- snippet:hologram-update -->
```java
ClaudeLib.api().holograms().find(this, "legacy").ifPresent(h -> {
    h.setLine(1, "&7Updated by code");       // in place, no respawn
    h.teleport(at.clone().add(0, 1, 0));      // move it
});
ClaudeLib.api().holograms().remove(this, "display");   // or display.delete()
```

`setLine` / `setLines` update in place when the line count and kinds (text/item) stay the same, otherwise
the hologram is rebuilt. `refresh()` re-resolves placeholders; `updateInterval(ticks)` does it automatically.

## Text and placeholders

- Every colour format of the [Colorizer](AGENT_GUIDE.md#recipe-7--colours-anywhere): MiniMessage, `&a`, `&#0098FF`, `<#0098FF>`...
- PlaceholderAPI `%...%`: on `ARMOR_STAND` / `DISPLAY` resolved without a player (server-wide placeholders);
  on `PACKET` resolved for each viewer.
- `PACKET` only: `{player}`, `{player_uuid}`, `{player_displayname}` of the viewer.

## Settings

| Builder method | Default | Applies to | Notes |
|---|---|---|---|
| `type(...)` | `DISPLAY` | — | backend |
| `lineSpacing(d)` | 0.27 | all | blocks between text lines (× `scale`) |
| `settings(s -> s.itemLineHeight(d))` | 0.55 | all | space of an item line |
| `viewDistance(n)` | 48 | all | `PACKET`: send range; `DISPLAY`: view range |
| `updateInterval(t)` | 0 | all | ticks between placeholder refreshes, 0 = static |
| `updateRange(n)` | 0 | all | blocks; timed refreshes only reach players this close (`PACKET`: per viewer; others: skipped while nobody is in range), 0 = no limit |
| `visibleByDefault(b)` | true | all | `false` = only players you `show(player)` |
| `textFormat(f)` | `AUTO` | all | `AUTO`, `MINIMESSAGE`, `LEGACY` |
| `billboard(b)` | `CENTER` | display, packet | `FIXED`, `VERTICAL`, `HORIZONTAL`, `CENTER` |
| `background(Color)` | vanilla | display, packet | `Color.fromARGB(a, r, g, b)` |
| `shadow(b)` / `seeThrough(b)` | false | display, packet | |
| `scale(f)` | 1 | display, packet | also scales spacing |
| `alignment(a)` | `CENTER` | display, packet | for text containing `
` |
| `settings(s -> s.clickWidth(f))` | 1.5 | all | click box width |

All settings are also available as `HologramSettings.builder()` → `settings(HologramSettings)`.

## Visibility

`hide(player)` / `show(player)` per player (kept across rejoins, by UUID); `canSee(player)` ignores distance.

## Common mistakes

1. **Calling from async threads** — every hologram method is main-thread only.
2. **`PACKET` without packetevents** — `spawn` throws; check `isAvailable` and fall back to `DISPLAY`.
3. **Expecting `{player}` on `ARMOR_STAND` / `DISPLAY`** — real entities show the same text to everyone; use `PACKET`.
4. **Expecting holograms to persist** — they are runtime only; spawn them on enable (e.g. from your config).
5. **Ids** must match `[a-z0-9_-]+` and are unique per plugin.

## Debug

`/claudelib dump-registry` lists every live hologram (owner, id, type, lines) and which types are available.
