# Item builders

`ClaudeLib.api().itemBuilders()` builds **real items for players**: kits, rewards, plugin items. Names and
lore take any ClaudeLib colour format (MiniMessage, `&a`, `&#RRGGBB`) and are not italic unless the text says
so. Menu icons don't need this: menus render their own items from `ItemTemplate`.

<!-- snippet:item-builder -->
```java
ItemBuilders items = ClaudeLib.api().itemBuilders();

ItemStack trap = items.of(Material.NETHERITE_SCRAP)
        .name("&#FF5555Trap")
        .lore("<gray>Right-click to place", "<dark_gray>Radius: 3")
        .glow(true)
        .pdc(new NamespacedKey(this, "item"), PersistentDataType.STRING, "trap")
        .build();
```

## Sources

| Method | Starts from |
|---|---|
| `of(Material)` | a new item (must be an item material) |
| `of(ItemStack)` | a copy of an existing item, meta included |
| `of(ItemTemplate)` | a menu item template (no placeholders; `source` and other menu-only materials are refused) |
| `fromConfig(section, fallback)` | a config section (keys below); `fallback` when `material` is missing or invalid, or the section is `null` |

## Builder methods

`material`, `amount` (1..99), `name`, `lore(List)` / `lore(String...)` (replace), `addLore` (append), `glow`,
`enchant(enchantment, level)` (unsafe levels allowed), `flags`, `unbreakable`, `hideTooltip`,
`customModelData`, `itemModel`, `color` (leather armour, potions), `skullOwner` (name, uuid,
`texture:<base64>`, `url:<textures url>`), `pdc(key, type, value)`, `meta(consumer)` (runs last, on build),
`viewer(player)` (PlaceholderAPI values in name and lore for that player), `copy()`, `build()`.
A lore line containing `\n` becomes several lines. `build()` can be called again and returns a new item.

## Config keys (`fromConfig`)

```yaml
items:
  wall:
    material: COBBLESTONE_WALL
    amount: 1
    name: "&#AAAAAAWall"          # or display_name
    lore:
      - "<gray>Blocks the way for 10s"
    glow: true                    # or enchanted
    enchantments:                 # map key: level, or list "key:level"
      unbreaking: 3
    flags: [HIDE_ENCHANTS]
    unbreakable: false
    hide_tooltip: false
    custom_model_data: 1001
    item_model: "myplugin:wall"
    color: "#FF0000"              # or "255,0,0"
    skull_owner: "Notch"
```

<!-- snippet:item-from-config -->
```java
ItemStack wall = ClaudeLib.api().itemBuilders()
        .fromConfig(getConfig().getConfigurationSection("items.wall"), Material.COBBLESTONE_WALL)
        .build();
```

Unknown materials, flags, enchantments, colours and models are skipped, never thrown.
