# ClaudeLib requirements

Requirements are used in blocks (`view_requirement`, `click_requirement`, `<kind>_requirement`,
`open_requirement`); see [SYNTAX.md](SYNTAX.md#requirement-blocks) for the block structure.

- Any type can be inverted with a leading `!`: `type: "!has permission"`.
- Values may contain placeholders; they are resolved when the requirement is tested.
- Numbers are compared after placeholder resolution (`1,000` is read as `1000`).
- A requirement that throws is treated as failed and logged.

## Built-in types

| Type | Keys | Passes when |
|---|---|---|
| `has permission` | `permission` | the player has the permission |
| `string equals` | `input`, `output` | resolved strings are equal |
| `string equals ignorecase` | `input`, `output` | equal ignoring case |
| `string contains` | `input`, `output` | `input` contains `output` |
| `regex matches` | `input`, `regex` (or `output`) | the whole `input` matches |
| `==` `!=` | `input`, `output` | numeric comparison; falls back to string equality if not numbers |
| `>` `>=` `<` `<=` | `input`, `output` | numeric comparison (false if not numbers) |
| `has item` | `material`, `amount` (1), `name`, `lore` | inventory holds `amount` of `material` whose name / a lore line *contains* the given plain text |
| `has exp` | `amount`, `level` (false) | `level: true` compares levels, else total experience points |
| `has money` | `amount` | Vault balance ≥ amount (false without Vault or for a negative amount) |
| `is near` | `location: world,x,y,z` (or `world`,`x`,`y`,`z`), `distance` (5) | player within distance |
| `cooldown` | `key`, `ticks` | not used in the last `ticks` for this menu + key; passing starts the cooldown. Kept when the player reconnects, lost on a server restart. Use it in click/open requirements, not in `view_requirement` (which is tested on every render and click) |
| `has next page` | — | current page < max page |
| `has previous page` | — | current page > 1 |

## Examples

```yaml
click_requirement:
  requirements:
    money: { type: has money, amount: 100 }
    level: { type: ">=", input: "%player_level%", output: 10 }
  deny_commands:
    - "[message] <red>You need $100 and level 10."
```

```yaml
view_requirement:
  minimum_requirements: 1           # any of these
  requirements:
    admin: { type: has permission, permission: shop.admin }
    owner: { type: string equals, input: "{player}", output: "{arg:owner}" }
```

```yaml
click_requirement:
  requirements:
    spam: { type: cooldown, key: buy, ticks: 20 }
  deny_commands: ["[actionbar] <red>Slow down!"]
```

## Custom types

Registered by plugins under their namespace (`type: claudeexample:has coins`); config keys are
passed to the plugin's `RequirementFactory` via `RequirementConfig`. A type that is not registered
yet when the menu loads produces a warning and is resolved on first use; until then it fails.
