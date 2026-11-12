# ClaudeLib recipes

Copy-paste solutions. Java code here is compiled as part of `claudelib-example`.

## Load menus shipped in your jar

<!-- snippet:load-yaml -->
```java
saveResource("menus/main.yml", false);
saveResource("menus/warps.yml", false);
MenuService menus = ClaudeLib.api().menus();
LoadResult result = menus.loadDirectory(this, getDataFolder().toPath().resolve("menus"));
result.errors().forEach(e -> getLogger().warning(e.toString())); // file:line path: message
```

## Confirm dialog with a callback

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

<!-- snippet:open-with-context -->
```java
ClaudeLib.api().menus().open(player, MenuId.of(this, "confirm"),
        MenuContext.builder()
                .put(Keys.CALLBACK, action)        // ContextKey<Runnable>
                .put(Keys.REASON, reason)          // shown via {ctx:reason}
                .build());
```

## Paginated list from your data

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
  empty_item: { material: LIGHT_GRAY_STAINED_GLASS_PANE, hide_tooltip: true }
items:
  entry:
    material: source
    display_name: "<aqua>{item:name}"
    lore: ["<gray>Click to teleport"]
  previous_page:
    material: ARROW
    slot: 45
    view_requirement: { requirements: { p: { type: has previous page } } }
    click_commands: ["[page] prev"]
  next_page:
    material: ARROW
    slot: 53
    view_requirement: { requirements: { n: { type: has next page } } }
    click_commands: ["[page] next"]
```

## Custom actions, requirements and placeholders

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

## Tabs with session state

```yaml
menu_title: "Settings — {state:tab}"
rows: 3
open_commands: ["[set_state] tab=general", "[refresh]"]
items:
  general_tab:
    material: PAPER
    slot: 0
    display_name: "<yellow>General"
    click_commands: ["[set_state] tab=general", "[refresh]"]
  audio_tab:
    material: NOTE_BLOCK
    slot: 1
    display_name: "<yellow>Audio"
    click_commands: ["[set_state] tab=audio", "[refresh]"]
  audio_volume:
    material: JUKEBOX
    slot: 13
    display_name: "<aqua>Volume"
    view_requirement:
      requirements:
        tab: { type: string equals, input: "{state:tab}", output: audio }
```

## Shop item with cost and feedback

```yaml
  buy_sword:
    material: IRON_SWORD
    slot: 13
    display_name: "<white>Iron sword <gray>— <gold>$250"
    click_requirement:
      requirements:
        money: { type: has money, amount: 250 }
        spam: { type: cooldown, key: buy_sword, ticks: 10 }
      deny_commands: ["[message] <red>You cannot afford that."]
    click_commands:
      - "[take_money] 250"
      - "[console] give {player} iron_sword 1"
      - "[sound] minecraft:entity.experience_orb.pickup 1 1.2"
```

## Open a menu for another player with arguments

```yaml
menu_title: "<aqua>Profile of {arg:target}"
rows: 3
open_command: profile
args: [target]
args_usage_message: "<red>Usage: /profile <player>"
items:
  head:
    material: PLAYER_HEAD
    skull_owner: "{arg:target}"
    slot: 13
    display_name: "<aqua>{arg:target}"
  stats:
    material: BOOK
    slot: 15
    click_commands: ["[open] stats {arg:target}"]   # stats.yml declares args: [target]
```

## Live-updating item

```yaml
update_interval: 20
items:
  clock:
    material: CLOCK
    slot: 4
    update: true
    display_name: "<yellow>Online: %server_online%"
```

## Item that changes by permission (priority)

```yaml
items:
  vip:
    material: DIAMOND
    slot: 13
    priority: 1
    view_requirement: { requirements: { v: { type: has permission, permission: club.vip } } }
    click_commands: ["[open] vip"]
  locked:
    material: COAL
    slot: 13
    priority: 2
    display_name: "<dark_gray>VIP only"
```

## Opening animation (slots appear one after another)

Waiting slots show `placeholder` (or nothing) and cannot be clicked; a click skips to the end.

```yaml
menu_title: "<gold>Daily reward"
rows: 3
animation:
  frames:
    0: [10]
    2: [11]
    4: [12]
    6: [13]
  sound: "minecraft:block.note_block.hat 1 2"
  finish_sound: "minecraft:entity.player.levelup 1 1"
  placeholder: { material: BLACK_STAINED_GLASS_PANE, display_name: " " }
items:
  day:
    material: CHEST
    slots: [10-13]
    display_name: "<yellow>Day reward"
    click_commands: ["[console] reward {player}", "[close]"]
```
