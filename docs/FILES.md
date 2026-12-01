# File updater

`ClaudeLib.api().files()` keeps YAML files in your data folder (`config.yml`, `messages.yml`, language
files, menus…) up to date with the copies bundled in your jar. When you ship a new version that adds
keys, servers get them automatically — no more outdated `messages.yml` with `Missing message: …`.

## Usage

Call it **before** loading the file — in `onEnable` and in your reload command — instead of
`saveDefaultConfig()` / `saveResource(...)`:

<!-- snippet:file-updater -->
```java
FileUpdater files = ClaudeLib.api().files();
files.update(this, "config.yml");             // creates it, or adds keys new in this version
reloadConfig();                               // getConfig() now sees the added keys
files.update(this, "messages.yml", UpdateOptions.builder()
        .ignore("custom")                     // user-managed section: never touched
        .removeObsolete(true)                 // drop keys no longer in the jar copy
        .build());
```

| Method | What it does |
|---|---|
| `update(plugin, "config.yml")` | `<dataFolder>/config.yml` ← jar `config.yml`, default options |
| `update(plugin, "lang/en.yml", options)` | same path in the jar and in the data folder |
| `update(plugin, "lang/en.yml", target, options)` | any file on disk (e.g. `lang/de.yml`) ← jar resource |

A missing jar resource is a programming error → `IllegalArgumentException`. Everything else
(invalid YAML on disk, I/O errors) is reported as `UpdateResult.Status.FAILED` and logged; the
file is never overwritten in that case.

## What happens

| File on disk | Result |
|---|---|
| missing | resource copied byte for byte → `CREATED` |
| has every key | not touched at all → `UP_TO_DATE` |
| keys missing | missing keys added with their jar comments → `UPDATED`, old file saved as `<file>.bak` |

Merge rules:
- **User values always win.** Only keys that are absent on disk are added.
- Lists and scalars are leaves: a list is never merged item by item.
- Type conflict (user scalar where the jar has a section, or vice versa) → user value kept.
- Key order: the user's order is kept; a new key is inserted right after the key that precedes it
  in the jar copy. Keys the user added (not in the jar) stay where they are.
- Comments: user comments are kept, new keys get the jar comments. Header/footer stay the user's.
- Keys may contain dots (`group.admin: …`); option and result paths use `.` as separator.
- The YAML writer normalises quoting/indentation when the file is rewritten (values are unchanged).

## Options

```yaml
# UpdateOptions.builder()
ignore: [items, custom]      # .ignore("items", "custom")  user-managed: kept exactly as on disk
remove_obsolete: false       # .removeObsolete(true)       remove keys that are not in the jar copy
backup: true                 # .backup(false)              write <file>.bak before rewriting
version_key: null            # .versionKey("config-version") always overwritten with the jar value
```

- `ignore` — if the path exists on disk nothing inside it is added or removed; if it is missing, the
  jar default is copied once. Use it for menu `items`, kit lists, user-defined message groups.
- `removeObsolete` never removes ignored paths or parents of ignored paths.
- `versionKey` lets you migrate later: read it after `update`, it always holds the jar's value.

## Result

`UpdateResult(file, status, added, removed, backup, error)`; `changed()` is true for `CREATED`/`UPDATED`.
`added` lists the top-most missing paths (adding section `warps` reports `warps`, not every child).
ClaudeLib already logs `Updated messages.yml: added 2 key(s) [coins, warp-teleport]` to your
plugin's logger, so checking the result is optional.

## Notes

- Blocking file I/O; call it at startup (normal for config loading) or from an async task.
- ClaudeLib uses it for its own `config.yml` and `messages.yml` (on start and `/claudelib reload`).
- Menu files: pass `.ignore("items")` so players' custom items are never re-added after deletion.
