# Changelog

All notable changes to ClaudeLib. The public API (`claudelib-api`) follows semantic versioning:
breaking API changes require a major version bump and an entry here.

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
