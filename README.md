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

## Samples

Java samples below are taken from [`claudelib-example`](claudelib-example/src/main/java/dev/claudelib/example/ExamplePlugin.java),
which the build compiles (shortened in places). `this` is your `JavaPlugin`.

### GUI menus — YAML

```yaml
# src/main/resources/menus/warps.yml  (menu id = file name: warps)
# yaml-language-server: $schema=https://raw.githubusercontent.com/4iterokk/ClaudeLib/master/schema/menu.schema.json
menu_title: "<dark_aqua>Warps <gray>({page}/{max_page})"
size: 54
open_command: [warps]               # registers /warps
pagination:
  slots: "10-16,19-25,28-34"
  source: claudeexample:warps       # ItemSource registered in Java (below)

items:
  entry:
    material: source                # template for every pagination entry
    display_name: "<aqua>{item:name}"
    lore: ["<gray>Click to teleport"]
  border:
    material: BLACK_STAINED_GLASS_PANE
    slots: [0-9, 17, 18, 26, 27, 35, 36-53]
    hide_tooltip: true
    priority: 100                   # lower number wins a slot; fillers use a high one
  vip:
    material: DIAMOND
    slot: 4
    display_name: "<gold>VIP lounge"
    view_requirement:
      requirements:
        vip: { type: has permission, permission: warps.vip }
    click_requirement:
      requirements:
        cooldown: { type: cooldown, key: vip, ticks: 40 }
      deny_commands: ["[actionbar] <red>Slow down!"]
    click_commands:
      - "[sound] entity.enderman.teleport"
      - "[console] warp vip {player}"
      - "[close]"
  next:
    material: ARROW
    slot: 53
    display_name: "<yellow>Next page"
    view_requirement: { requirements: { more: { type: has next page } } }
    click_commands: ["[page] next"]
```

```java
// Load every menu in plugins/<YourPlugin>/menus/
saveResource("menus/main.yml", false);
saveResource("menus/warps.yml", false);
MenuService menus = ClaudeLib.api().menus();
LoadResult result = menus.loadDirectory(this, getDataFolder().toPath().resolve("menus"));
result.errors().forEach(e -> getLogger().warning(e.toString())); // file:line path: message

// Feed the paginated slots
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

### GUI menus — Java builder and context

```java
public static final ContextKey<Runnable> CALLBACK = ContextKey.of("callback", Runnable.class);
public static final ContextKey<String> QUESTION = ContextKey.of("question", String.class);

MenuDefinition confirm = Menu.builder(this, "confirm")
        .title("<red>Are you sure? <gray>{ctx:question}")
        .rows(3)
        .item(MenuItem.builder()
                .slot(11)
                .item(ItemTemplate.of(Material.LIME_WOOL).name("<green>Yes"))
                .onClick(ClickType.LEFT, ctx -> {
                    ctx.context().get(CALLBACK).run();
                    ctx.session().close();
                }))
        .item(MenuItem.builder()
                .slot(15)
                .item(ItemTemplate.of(Material.RED_WOOL).name("<red>No"))
                .actions("[back]"))                // string actions work in Java too
        .build();
ClaudeLib.api().menus().register(confirm);

// Open it with typed values
Runnable reset = () -> coins.remove(player.getUniqueId());
ClaudeLib.api().menus().open(player, MenuId.of(this, "confirm"),
        MenuContext.builder()
                .put(CALLBACK, reset)              // ContextKey<Runnable>
                .put(QUESTION, "Reset coins?")     // shown via {ctx:question}
                .build());
```

### Commands

```java
static final Argument<Player> TARGET = Argument.player("target");
static final Argument<Integer> AMOUNT = Argument.integer("amount", 1, 1000).optional(25);
static final Argument<String> REASON = Argument.greedyString("reason").optional("Banned by an operator");
static final Flag<Boolean> SILENT = Flag.of("silent").aliases("s")         // -silent / -s at the end
        .permission("claudeexample.ban.silent");

ClaudeCommand.builder(this, "example")
        .aliases("ex")
        .description("ClaudeLib demo")
        .playerOnly()
        .executes(ctx -> ctx.reply("<gray>Try <yellow>/example coins"))   // plain /example
        .subcommand(ClaudeCommand.sub("coins")
                .description("Add coins")
                .argument(AMOUNT)                                       // /example coins [amount]
                .cooldownTicks(20)
                .executes(ctx -> giveCoins(ctx.player(), ctx.get(AMOUNT))))
        .subcommand(ClaudeCommand.sub("ban")
                .description("Ban animation")
                .permission("claudeexample.ban")                        // + parent permissions
                .arguments(TARGET, REASON)                              // /example ban <target> [reason...]
                .flag(SILENT)                                           // ... [-silent]
                .executes(ctx -> {
                    Player target = ctx.get(TARGET);
                    if (target.equals(ctx.sender())) {
                        ctx.fail("<red>You cannot ban yourself.");    // throws CommandException
                    }
                    if (!ctx.has(SILENT)) {                             // /example ban Steve griefing -s
                        Bukkit.broadcast(ClaudeLib.api().colors().colorize("&c" + target.getName() + " was banned."));
                    }
                    banWithAnimation(target, ctx.get(REASON));
                }))
        .register();                                                    // no plugin.yml entry needed
```

Custom argument type with tab completion:

```java
ArgumentType<Warp> warpType = ArgumentTypes.of("warp",
        (sender, input) -> {
            Warp warp = warps.get(input.toLowerCase(Locale.ROOT));
            if (warp == null) {
                throw new ArgumentParseException("<red>No warp named <white>" + input);
            }
            return warp;
        },
        (sender, prefix) -> List.copyOf(warps.keySet()));               // filtered by prefix for you
Argument<Warp> warpArg = Argument.of("warp", warpType);

ClaudeCommand.builder(this, "exwarp")
        .permission("claudeexample.warp")
        .playerOnly()
        .argument(warpArg)
        .executes(ctx -> ctx.player().teleport(ctx.get(warpArg).location()))
        .register();
```

### Actions

```java
// Run action lines anywhere — no menu needed
ClaudeLib.api().actions().run(this, player, "[actionbar] <green>Saved! -d:3s");

// Compile once (e.g. from config), run many times; {arg:amount} comes from the context
ActionScript coinReward = api.actions().compile(this,
        "[sound] entity.player.levelup -v:0.6 -p:2",
        "[title] <gold>+{arg:amount} coins;<gray>Keep it up! -stay:2s",
        "[bossbar] <yellow>Coin boost -c:yellow -d:10s -countdown -id:coins");
coinReward.errors().forEach(e -> getLogger().warning(e.toString()));
coinReward.run(player, MenuContext.builder().arg("amount", "25").build());

// Your own action with flags. YAML: "[claudeexample:give_coins] 25 -silent"
api.actions().register(this, ActionType.builder("give_coins")
        .description("Gives the player coins")
        .flag(ActionFlag.integer("amount", "Coins to give (default 10)", "a"))
        .flag(ActionFlag.toggle("silent", "No chat message", "s"))
        .handler(ctx -> {
            ActionArgs args = ctx.args();
            int amount = args.word(0).flatMap(ActionArgs::parseInt).orElse(args.integer("amount", 10));
            coins.merge(ctx.player().getUniqueId(), amount, Integer::sum);
            if (!args.has("silent")) {
                ctx.player().sendMessage(ctx.text("<gold>+" + amount + " coins"));
            }
        })
        .build());
```

### Requirements and placeholders

```java
// YAML: { type: claudeexample:has coins, amount: 50 }
api.requirements().register(this, "has coins", RequirementFactory.of(cfg -> {
    int amount = cfg.requireInt("amount");
    return ctx -> coins.getOrDefault(ctx.player().getUniqueId(), 0) >= amount;
}), "amount: <int>");

// YAML: "{claudeexample:coins}"
api.placeholders().register(this, "coins",
        (ctx, key) -> String.valueOf(coins.getOrDefault(ctx.player().getUniqueId(), 0)));
```

```yaml
rich_club:
  material: GOLD_BLOCK
  slot: 13
  lore: ["<gray>Coins: <gold>{claudeexample:coins}"]
  view_requirement:
    requirements:
      rich: { type: claudeexample:has coins, amount: 50 }
```

### Colours

```java
Colorizer colors = ClaudeLib.api().colors();   // MiniMessage, &a, &#0098FF, §x§0§0§9§8§F§F, <#0098FF>
player.sendMessage(colors.colorize("&#0098FFYou have <bold>" + coins + "</bold> &6coins"));
player.sendMessage(colors.colorize(player, "&7Balance: &a%vault_eco_balance%"));   // + PlaceholderAPI
meta.displayName(colors.colorizeItem("&6Legendary Sword"));                         // no italics
String scoreboardTitle = colors.legacy("&x&0&0&9&8&F&FCoins");                      // "§x§0§0§9§8§f§fCoins"
```

### Holograms

```java
HologramService holograms = ClaudeLib.api().holograms();

// Display entities: billboard, background, shadow, scale
Hologram display = Hologram.builder(this, "display")
        .type(HologramType.DISPLAY)
        .location(at)
        .line("<gradient:#ff5555:#ffaa00>Display entities")
        .item(new ItemStack(Material.DIAMOND))
        .background(Color.fromARGB(96, 0, 0, 0))
        .billboard(Display.Billboard.VERTICAL)
        .shadow(true)
        .spawn();

// Client-side via packetevents: per-viewer {player} and PlaceholderAPI
if (holograms.isAvailable(HologramType.PACKET)) {
    Hologram.builder(this, "packet")
            .type(HologramType.PACKET)
            .location(at.clone().add(3, 0, 0))
            .lines("<aqua>Packet hologram", "<gray>Hello <white>{player}</white>!")
            .viewDistance(32)
            .spawn();
}

// Clicks: Java handler and/or action lines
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

// Live updates
holograms.find(this, "display").ifPresent(h -> h.setLine(0, "<green>Updated"));
holograms.remove(this, "display");
```

### Particles

```java
ParticleService particles = ClaudeLib.api().particles();
Location feet = player.getLocation();

// One-shot effects and shapes
particles.spawn(ParticleEffect.of(Particle.HEART).count(5).spread(0.4), player.getEyeLocation());
particles.draw(ParticleEffect.dust(Color.AQUA, 1f), Shape.circle(1.5, 40), feet);
particles.draw(ParticleEffect.dust(0xFF55FF, 1.2f), Shape.heart(1.2, 50).face(feet.getYaw(), 0),
        feet.clone().add(0, 2.6, 0), List.of(player));        // only this player sees it

// Tick-based animation that follows the player
Shape ring = Shape.circle(1, 32);
ParticleEffect cyan = ParticleEffect.dust(Color.fromRGB(0x00E5FF), 1.2f);
ParticleAnimation shock = ParticleAnimation.builder()
        .stage(0, 20, f -> f.draw(cyan, ring.scale(2.5 - 2 * f.progress()).rotateY(f.tick() * 9), 0, 0.1, 0))
        .at(20, f -> f.spawn(ParticleEffect.of(Particle.EXPLOSION)))
        .backend(ParticleBackend.AUTO)                       // async packets if packetevents is installed
        .build();
particles.register(this, "shock", shock);                    // YAML: "[particle_animation] claudeexample:shock"
particles.play(this, shock, ParticleTarget.follow(player))
        .whenDone(t -> player.sendMessage("Shock done, cancelled: " + t.isCancelled()));

// Presets: ban, kick, freeze, celebrate, teleport, aura
particles.play(this, ParticlePresets.ban(), target.getLocation())
        .whenDone(t -> target.ban(reason, (Date) null, null, true));
```

### File updater

```java
FileUpdater files = ClaudeLib.api().files();
files.update(this, "config.yml");             // creates it, or adds keys new in this version
reloadConfig();                               // getConfig() now sees the added keys
files.update(this, "messages.yml", UpdateOptions.builder()
        .ignore("custom")                     // user-managed section: never touched
        .removeObsolete(true)                 // drop keys no longer in the jar copy
        .build());
```

## Use it in your plugin

1. Put `ClaudeLib.jar` in `plugins/` (optional: PlaceholderAPI, Vault, packetevents).
2. Add `depend: [ClaudeLib]` to your `plugin.yml`.
3. Depend on the API with `compileOnly` from [JitPack](https://jitpack.io/#4iterokk/ClaudeLib) (any git tag works):

```kotlin
repositories {
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://jitpack.io")
}
dependencies { compileOnly("com.github.4iterokk.ClaudeLib:claudelib-api:v2.0") }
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
