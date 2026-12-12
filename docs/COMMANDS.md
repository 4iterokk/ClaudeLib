# Commands — `ClaudeLib.api().commands()`

One command style for every plugin built on ClaudeLib: a fluent `ClaudeCommand` builder with
subcommands, typed arguments, flags (`-silent`), permissions, sender checks, cooldowns, generated help/usage and tab
completion. Messages come from ClaudeLib's `messages.yml` (`command-*` keys), so all plugins look the same.

- Commands are registered at runtime through the server's CommandMap: **no `commands:` entry in
  `plugin.yml`**. If another plugin owns the label, yours stays reachable as `/<yourplugin>:<name>`.
- Commands are unregistered automatically when your plugin disables. Register them in `onEnable`
  (main thread).
- Executors run on the main thread. Never do blocking I/O there; hand it to an async task.

## Arguments
Keep arguments in constants and read them type-safely with `ctx.get(ARG)`.

<!-- snippet:command-arguments -->
```java
static final Argument<Player> TARGET = Argument.player("target");
static final Argument<Integer> AMOUNT = Argument.integer("amount", 1, 1000).optional(25);
static final Argument<String> REASON = Argument.greedyString("reason").optional("Banned by an operator");
static final Flag<Boolean> SILENT = Flag.of("silent").aliases("s")         // -silent / -s at the end
        .permission("claudeexample.ban.silent");
```

| Factory | Value | Notes |
|---|---|---|
| `Argument.string(name)` | `String` | one word |
| `Argument.greedyString(name)` | `String` | rest of the line; must be last |
| `Argument.integer(name[, min, max])` | `Integer` | ranges of ≤ 20 values are suggested |
| `Argument.decimal(name[, min, max])` | `Double` | finite numbers |
| `Argument.bool(name)` | `Boolean` | `true/false`, `yes/no`, `on/off` |
| `Argument.player(name)` | `Player` | online, visible to the sender |
| `Argument.offlinePlayer(name)` | `OfflinePlayer` | from the server cache only (no blocking lookup) |
| `Argument.world(name)` | `World` | loaded worlds |
| `Argument.material(name)` | `Material` | `diamond_sword`, `minecraft:diamond_sword` |
| `Argument.choice(name, values...)` | `String` | case-insensitive, returned as declared |
| `Argument.enumOf(name, Type.class)` | enum | case-insensitive, `-` = `_` |
| `Argument.of(name, ArgumentType)` | any | custom types, see below |

Modifiers (each returns a copy): `.optional()` (absent → `ctx.find(ARG)` is empty), `.optional(value)`,
`.optionalOr(sender -> value)` (e.g. default to the sender), `.suggests((sender, prefix) -> list)`,
`.suggests("1", "16", "64")`. Required arguments come before optional ones; a greedy argument is last.
Argument names match `[a-z0-9_-]+`.

## Flags
Flags are typed at the **end** of a command, after the positional arguments, with the same syntax as
action flags: `/ban Steve griefing -silent`.

| Factory | Syntax | Read with |
|---|---|---|
| `Flag.of("silent")` | `-silent` (set), `-silent:false` (unset) | `ctx.has(SILENT)` |
| `Flag.value("days", ArgumentTypes.integer(1, 365))` | `-days:7` | `ctx.find(DAYS)` → `Optional<Integer>` |

Modifiers (each returns a copy): `.aliases("s")` (`-s`), `.permission("bans.silent")`
(`command-flag-no-permission` otherwise), `.description(text)` (shown in `registry.json`).
Add them with `.flag(SILENT)` / `.flags(SILENT, DAYS)`; usage shows `[-silent] [-days:<integer>]`.

- Only flags declared on the executed node are recognised; any other `-word` is a normal argument
  (so `-5` for a number still works). Names match `[a-z][a-z0-9_-]*`.
- Only **trailing** tokens are flags: in `/ban Steve -silent griefing` the word `-silent` is part of the
  reason. Trailing flags are removed before a greedy argument is read, so `<reason...>` never contains them.
- Repeating a flag: the last one wins. A value flag without a value (`-days`) → `command-flag-missing-value`.
- Tab completion suggests unused flags after `-`, after all positional arguments, and values after `-days:`.

## Builder
<!-- snippet:command-builder -->
```java
ClaudeCommand.builder(this, "example")
        .aliases("ex")
        .description("ClaudeLib demo")
        .playerOnly()
        .executes(ctx -> confirm(ctx.player(), "reset coins", () -> {   // plain /example
            coins.remove(ctx.player().getUniqueId());
            ctx.reply("<gray>Coins reset.");
        }))
        .subcommand(ClaudeCommand.sub("coins")
                .description("Add coins")
                .playerOnly()
                .argument(AMOUNT)                                       // /example coins [amount]
                .cooldownTicks(20)
                .executes(ctx -> giveCoins(ctx.player(), ctx.get(AMOUNT))))
        .subcommand(ClaudeCommand.sub("holograms")
                .description("Hologram demo")
                .playerOnly()
                .executes(ctx -> spawnHolograms(ctx.player().getLocation().add(0, 2.5, 0))))
        .subcommand(ClaudeCommand.sub("particles")
                .description("Particle demo")
                .playerOnly()
                .executes(ctx -> particles(ctx.player())))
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

| Method | Notes |
|---|---|
| `ClaudeCommand.builder(plugin, name)` | top-level command |
| `ClaudeCommand.sub(name)` | subcommand, passed to `.subcommand(...)` |
| `.aliases(...)`, `.description(text)` | description is shown in help |
| `.permission(node)` | required together with all parents' permissions; hidden from help/tab otherwise |
| `.playerOnly()`, `.consoleOnly()`, `.senders(SenderType)` | default `ANY` |
| `.argument(arg)`, `.arguments(a, b, ...)` | positional, typed |
| `.flag(flag)`, `.flags(a, b, ...)` | trailing `-name` / `-name:value` |
| `.executes(ctx -> ...)` | a node without an executor shows its help |
| `.cooldownTicks(n)` | per player and node, after a successful run |
| `.hidden()` | runs, but not shown in help or tab completion |
| `.usage("<x> <y> <z>")` | replaces the generated argument usage |
| `.build()` / `.register()` | `register()` = `ClaudeLib.api().commands().register(build())` |

Invalid definitions (no executor and no subcommands, required after optional, greedy not last,
duplicate argument, flag or subcommand names) throw `IllegalArgumentException` on `build()`.

## Context
`CommandContext ctx`: `sender()`, `player()` (sends `command-players-only` if not a player), `plugin()`,
`command()`, `label()`, `rawArgs()`, `get(ARG)`, `find(ARG)`, `get("name", Type.class)`, `has(FLAG)`, `find(FLAG)`,
`reply("<green>text")` (MiniMessage + `&` + hex), `fail("<red>text")` (throws `CommandException`),
`sendUsage()`, `sendHelp()`. Throw `new CommandException(text)` anywhere in your code to abort with a message.
Other exceptions are logged by your plugin's logger and the sender gets `command-error`.

## Custom argument types
<!-- snippet:command-custom-type -->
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
        .description("Teleport to a warp")
        .permission("claudeexample.warp")
        .playerOnly()
        .argument(warpArg)
        .executes(ctx -> {
            Warp warp = ctx.get(warpArg);
            ctx.player().teleport(warp.location());
            ctx.reply("<green>Teleported to " + warp.name());
        })
        .register();
```

`ArgumentParseException(text)` sends the text; `ArgumentParseException.key("invalid-number", "input", in)`
uses `command-invalid-number` from `messages.yml`. Implement `ArgumentType<T>` directly for greedy types
(`greedy()` returns `true`).

## Dispatch rules
1. Root permission → walk subcommands by name/alias (case-insensitive); a matched subcommand the sender
   lacks permission for → `command-no-permission`.
2. Node without executor → `command-unknown-subcommand` (if a word was given) + help.
3. Sender type → `command-players-only` / `command-console-only`.
4. Trailing flags (right to left): permission → `command-flag-no-permission`, value parsed by its type.
5. Arguments parsed in order; missing required or extra words → `command-usage`; parse errors → the type's message.
6. Cooldown → `command-cooldown`, then the executor.

## Messages (`plugins/ClaudeLib/messages.yml`)
`command-no-permission`, `command-players-only`, `command-console-only`, `command-usage` (`<usage>`),
`command-unknown-subcommand` (`<input>`, `<command>`), `command-help-header` (`<command>`, `<description>`),
`command-help-entry` (`<usage>`, `<description>`), `command-cooldown` (`<seconds>`), `command-error`,
`command-invalid-number`, `command-number-out-of-range` (`<min>`, `<max>`), `command-invalid-boolean`,
`command-player-not-online`, `command-player-unknown`, `command-invalid-world`, `command-invalid-material`,
`command-invalid-choice` (`<choices>`), `command-flag-no-permission` (`<flag>`), `command-flag-missing-value`
(`<flag>`, `<usage>`). `<argument>` (`-name` for flags) and `<input>` are available in every argument error.

## Verify
`/claudelib dump-registry` lists every command under `commands` with owner, usage, permission,
arguments, flags and subcommands.
