# TO-DO — ClaudeLib

> Open work for this repo. Spec and rules: [`AGENTS.md`](AGENTS.md) (read it first).
> Take a task, finish it in one Conventional Commit, then tick it (`[x]`) or remove it here in the same commit.
> Priority: **P1** = next, **P2** = soon, **P3** = nice to have.

## Done (milestones M1–M6, releases up to 1.10)
- [x] M1 Skeleton: Gradle multi-module, `plugin.yml`, run-paper, CI, public API.
- [x] M2 Static menus: YAML parser with line numbers, item renderer, safety listeners, `/claudelib open|reload`.
- [x] M3 Logic: text pipeline (placeholders, PAPI, MiniMessage/legacy/hex, escaping), action and requirement engines.
- [x] M4 Dynamic: `update_interval`, pagination with `ItemSource`, `[back]` history, opening animations.
- [x] M5 Agent kit: docs, `AGENT_GUIDE.md`, `llms.txt`, JSON Schema, `validate`, `dump-registry`, snippet test.
- [x] M6 Hardening: safety tests, clean reload with open menus, `config.yml` / `messages.yml`.
- [x] Colorizer API (1.5), holograms (1.6), particles (1.7), file updater (1.9).
- [x] Command builder API `api.commands()` / `ClaudeCommand` (1.10).

## Commands (`api.commands()`)
- [ ] **P1** MockBukkit tests: dispatch to subcommands, alias match, permission inheritance, sender type,
      required/optional/greedy arguments, defaults, tab completion, cooldown, unregister on plugin disable.
- [ ] **P2** Per-plugin message overrides: let a command (or its owner plugin) supply its own `messages.yml`
      keys for `command-*` messages instead of ClaudeLib's.
- [ ] **P2** Native Brigadier registration (Paper `LifecycleEvents.COMMANDS`) as an option, so clients get
      argument highlighting and typed validation; keep the CommandMap path as the default.
- [ ] **P2** More argument types: `duration` (`1h30m`), `location`/`coordinates`, `entityType`, `sound`,
      `namespacedKey`, comma-separated lists.
- [ ] **P3** Async suggestions for expensive tab completions (DB-backed names).
- [ ] **P3** Flags/switches (`-s`, `--silent`) parsed independently of positional arguments.
- [ ] **P3** Optional YAML aliases/permission overrides for Java-built commands (`plugins/<Plugin>/commands.yml`).

## Menus
- [ ] **P2** Anvil / sign text input GUIs (was a v1 non-goal).
- [ ] **P2** Chat-based input prompt (`[input] <prompt>` → `{state:<key>}`), with timeout and cancel word.
- [ ] **P3** Per-player item cooldown display (remaining time placeholder for `cooldown` requirements).

## Plugin
- [ ] **P3** Optional bStats metrics (off by default; spec §6) — must stay a shaded, relocated, opt-in dependency.
- [ ] **P3** `/claudelib debug` for commands: show registered tree, permissions and owner.

## Docs
- [ ] **P2** Keep `docs/AGENT_GUIDE.md` ≤ 300 lines as features grow: move long recipes to `RECIPES.md`
      and keep only links there.

## Out of scope (do not start without the owner's OK)
- Folia, Spigot/Bukkit (non-Paper), versions below 1.21.4.
- JavaScript requirements, Bedrock/Geyser forms, NMS/reflection.
