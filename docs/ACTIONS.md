# ClaudeLib actions

An action line is `"<modifiers> [type] text -flag:value -switch"`. Lines appear in `open_commands`,
`close_commands`, `*_click_commands`, requirement `success_commands` / `deny_commands`, in Java
via `ClickAction.of("...")`, `MenuItem.Builder#actions(...)` or `ActionContext#run(...)`, and
**outside menus** via `ActionScript` (see [Running actions from your plugin](#running-actions-from-your-plugin)).

## Modifiers

| Modifier | Effect |
|---|---|
| `<delay=20>` | Run 20 ticks later (skipped if the player left). Durations work too: `<delay=2s>`. |
| `<chance=50>` | Run with 50 % probability (0..100). |

`"<delay=40> <chance=10> [message] <gold>Lucky!"` — modifiers can be combined, before the `[type]`.

## Flags

Actions declare flags; they can appear anywhere after the `[type]`:

| Form | Meaning |
|---|---|
| `-pitch:2`, `-pitch=2`, `--pitch:2` | flag with a value |
| `-p:2` | the same flag by alias |
| `-all` | switch (on); `-all:false` turns it off |
| `-sub:"<gray>two words"` | quoted value (single or double quotes) |
| `\-all` | literal text `-all`, not a flag |
| `-5` | text — flag names start with a letter |

Durations (`-d`, `-stay`, ...) accept ticks `40`, `40t`, seconds `2s` / `1.5s`, `500ms`, `1m`, `1h`.

Literal flag values are type-checked when the menu loads (`-p:loud` is an error); values with
placeholders (`-a:{arg:level}`) are checked when they run. Unknown flags stay in the text and produce
a load **warning** with a "did you mean" hint. Flags are split off **before** placeholders are
resolved, so a placeholder value (`{arg:x}` = `"hi -all"`) can never inject a flag; flag values
themselves are resolved with command sanitizing.

## Argument handling

Placeholders in the arguments are resolved for the acting player. Text actions (`message`,
`broadcast`, `actionbar`, `title`, `bossbar`) escape player-controlled values before MiniMessage parsing.
Command-like actions sanitise every substituted value: `;`, newlines and a leading `/` are removed.
Substituted values are never scanned for placeholders again: an argument `%some_placeholder%` stays text.

**`[console]` and `[op]`** run with elevated permissions, so each placeholder (`%...%` too) must also resolve to
**exactly one word** that is not a selector (`@a`, `*`). Otherwise `/pay Me 1000000` would turn
`[console] eco give {arg:target} 10` into `eco give Me 1000000 10`. An unsafe command is not run, a warning is
logged once, and the rest of the action list is skipped. Where the command really takes free text (always the last
argument), opt in with `...`: `[console] mail send {arg:target} {arg:message...}`. Never use `...` for a value
that is followed by more arguments. PlaceholderAPI values have no opt-in.

**Stopping the list.** When `[take_money]` or `[give_money]` fails (not enough money, no economy, a negative or
invalid amount) or an unsafe `[console]`/`[op]` command is refused, the remaining actions of the same list do not
run, so put the payment first. A `<delay=...>` action runs after the list has finished and cannot stop it:
never delay the payment. In `success_commands` such a failure makes the requirement fail.

## Built-in actions

**Receivers.** Display actions (`message`, `actionbar`, `title`, `sound`, `bossbar`,
`bossbar_hide`, `effect`, `remove_effect`) go to the acting player by default. Add `-all` (every
online player) or `-world` (players in the same world), optionally filtered with `-perm:<permission>`.

| Action | Arguments and flags | Notes |
|---|---|---|
| `[player]` | command without `/` | Runs as the player: `[player] spawn` |
| `[console]` | command | Runs as console: `[console] give {player} diamond 1` |
| `[op]` | command | Runs as the player with temporary op. **Disabled** unless `allow-op-action: true`. |
| `[chat]` | message | The player says it in chat. |
| `[message]` | text · receivers | Chat message: `[message] <green>Hi {player}`, `[message] <gold>Event! -all` |
| `[broadcast]` | text · `-world` `-perm:` | Everyone + console; `[broadcast] <red>Restart -perm:staff.notify` |
| `[actionbar]` | text · `-duration`/`-d` · receivers | `-d:5s` keeps it visible (vanilla fades after ~2s). |
| `[title]` | `title;subtitle` · `-in` `-stay` `-out` `-subtitle`/`-sub` · receivers | Times default 10/40/10 ticks: `[title] <gold>Win!;<gray>GG -stay:3s`. Old form `title;subtitle;10;40;10` still works. |
| `[sound]` | `key [volume] [pitch]` · `-volume`/`-v` `-pitch`/`-p` `-source`/`-s` · receivers | `[sound] entity.player.levelup -v:0.5 -p:2 -s:ui` (`minecraft:` optional). Flags override positional values. Sources: master, music, record, weather, block, hostile, neutral, player, ambient, voice, ui. |
| `[bossbar]` | text · `-color`/`-c` `-style`/`-o` `-progress`/`-p` `-duration`/`-d` `-countdown` `-id` · receivers | `[bossbar] <red>Boss fight -c:red -o:10 -d:30s -countdown -id:boss`. Colors: pink, blue, red, green, yellow, purple, white. Styles: progress, 6, 10, 12, 20. Default 5s; `-d:0` = until hidden. Same `-id` (default `default`) replaces the previous bar. |
| `[bossbar_hide]` | `[id]` · receivers | Hide one bar, or every bar shown by `[bossbar]`. |
| `[effect]` | `type` · `-duration`/`-d` `-amplifier`/`-a` `-infinite` `-ambient` `-hide-particles` `-hide-icon` · receivers | `[effect] speed -d:30s -a:1`. Defaults: 30s, amplifier 0 (level I). |
| `[remove_effect]` | `type` or `all` · receivers | `[remove_effect] poison` |
| `[open]` | `menu [args...]` | One written word is one argument, even if its value contains spaces. Menu = its `id:` (default: file name). `[open] stats {player}` checks the current plugin first, then a unique match in any plugin; `[open] shop:main` is exact. Args map onto the target's `args:`. |
| `[back]` | — | Reopen the previous menu (page and state restored). Closes if there is no history. |
| `[close]` | — | Close the menu (runs `close_commands`). |
| `[refresh]` | — | Re-render all items (and title). |
| `[page]` | `next`, `prev`, `first`, `last`, `<n>` | Pagination. |
| `[connect]` | server | BungeeCord/Velocity `Connect` plugin message. |
| `[give_money]` | amount | Vault deposit (needs Vault + an economy plugin). Failure stops the list. |
| `[take_money]` | amount | Vault withdraw; `0` is free. Failure stops the list. Pair with a `has money` requirement to tell the player why. |
| `[set_state]` | `key=value` | Session variable, read with `{state:key}`. Empty value removes it. Follow with `[refresh]` to show changes. |
| `[particle]` | `type` · `-count`/`-c` `-spread`/`-s` `-speed` `-y` `-color` `-to` `-size` `-material`/`-m` `-force` `-self` | Particles 1 block above the player's feet (`-y` changes it), seen by players within 32 blocks or only the player with `-self`: `[particle] flame -c:20 -s:0.4 -speed:0.02`, `[particle] dust -color:#FF0000 -size:1.5 -c:10 -s:0.3`, `[particle] block -m:diamond_block -c:30 -s:0.5`. `minecraft:` optional. Uses the packet backend when packetevents is installed. See [PARTICLES.md](PARTICLES.md). |
| `[particle_animation]` | `plugin:id` · `-follow` `-self` | Plays a named animation (`ParticleService.register`) at the player's position, or moving with them (`-follow`). Built-ins: `claudelib:ban`, `kick`, `freeze`, `celebrate`, `teleport`, `aura` (bare ids work when unique). |

Boss bars and repeating action bars are removed when the player quits or ClaudeLib disables.

## Custom actions

Plugins register actions under their namespace. A simple handler gets the raw text:

```yaml
click_commands:
  - "[claudeexample:heal] 10"     # handler gets ctx.argument() == "10"
```

See the Java snippet in [AGENT_GUIDE.md](AGENT_GUIDE.md#recipe-4--custom-action-requirement-placeholder).

For flags, register an `ActionType`. Declared flags are validated at load time, listed by
`/claudelib dump-registry`, and read through `ctx.args()` (aliases already mapped to the name):

<!-- snippet:action-type -->
```java
// YAML: "[claudeexample:give_coins] 25 -silent"  or  "[claudeexample:give_coins] -amount:{arg:n} -s"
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

| API | Purpose |
|---|---|
| `ActionFlag.text / integer / decimal / duration / toggle(name, description, aliases...)` | Declare a flag. |
| `ActionType.Builder#argument(ArgumentMode)` | `PLAIN` (default: placeholders resolved), `COMMAND` (values sanitised), `TEMPLATE` (unresolved; format with `ctx.text(...)`). |
| `ctx.args().text()` / `words()` / `word(i)` | Positional text without flags. |
| `ctx.args().has / flag / string / integer / decimal / bool / ticks / enumValue` | Read flags with defaults. |
| `ctx.text(template)` | Placeholders (escaped) + MiniMessage/legacy → `Component`. |
| `ActionArgs.parse(raw)` | Parse flags yourself (lenient: every `-name` token is a flag). |

Simple actions (no declared flags) keep the full text in `ctx.argument()`; `ctx.args()` parses it leniently.

## Running actions from your plugin

Actions are not tied to menus. Compile lines once (for example from your `config.yml`) and run
them for any player — rewards, kill streaks, join messages:

<!-- snippet:action-script -->
```java
// Compile once (e.g. from config), run anywhere - no menu needed.
coinReward = api.actions().compile(this,
        "[sound] entity.player.levelup -v:0.6 -p:2",
        "[title] <gold>+{arg:amount} coins;<gray>Keep it up! -stay:2s",
        "[bossbar] <yellow>Coin boost -c:yellow -d:10s -countdown -id:coins");
coinReward.errors().forEach(e -> getLogger().warning(e.toString()));
```

<!-- snippet:action-script-run -->
```java
coinReward.run(player, MenuContext.builder().arg("amount", "25").build());   // {arg:amount}
// one-off lines:
ClaudeLib.api().actions().run(this, player, "[actionbar] <green>Saved! -d:3s");
```

- `compile` never throws: bad lines are `ConfigError`s with path `actions[i]` and are skipped.
- `run` may be called from any thread; it switches to the main thread.
- `MenuContext` args and values become `{arg:x}` / `{ctx:x}` placeholders.
- Outside a menu, `ctx.menu()` is a virtual empty menu `<yourplugin>:_actions`, `[open] id` opens
  your plugin's menus, and menu-only actions (`[page]`, `[refresh]`, `[back]`, `[set_state]`) do nothing.
- An `ActionScript` is a `ClickAction`, so it can be passed to menu builders as well.

`/claudelib dump-registry` lists every registered action with its owner, usage, description and flags.
