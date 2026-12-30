---
title: Crate files
nav_order: 2
parent: Config Reference
---

# Crate files

Each file in `plugins/EzCrates/crates/` is one crate. The file name is the crate id
and may use `a-z`, `0-9`, `_` and `-`. Run `/ezcrates reload` after editing.

```yml
display-name: "<gold>Example Crate"
key:
  material: TRIPWIRE_HOOK
  name: "<gold>Example Key"
rewards:
  diamonds:
    weight: 60
    type: item
    items:
      - material: DIAMOND
        amount: 3
  money:
    weight: 30
    type: money
    amount: 250
  apple:
    weight: 10
    type: command
    commands:
      - "minecraft:give %player% golden_apple 1"
```

## Crate settings

| Key | Description |
| :--- | :--- |
| `display-name` | Name in [MiniMessage](https://docs.advntr.dev/minimessage/format.html) format. Title of the opening menu |
| `key.material` | Item used for physical keys (default `TRIPWIRE_HOOK`) |
| `key.name` | Name of the physical key, in MiniMessage format |
| `rewards` | At least one reward |
| `animation` | Optional. Overrides the [animation](../animations) defaults |
| `hologram` | Optional. Overrides the [crate display](../holograms) defaults |

Each reward may also set `icon` and `name` for the [opening menu](../animations).

## Rewards and odds

Left-clicking a crate shows every reward with its chance. The preview and the opening
use the same weights. Crates with more than 45 rewards are split into pages.

Each reward has a `weight` (a whole number above 0) and a `type`. The chance of a
reward is its weight divided by the total weight of the crate. In the example above
the weights add up to 100, so they read as percentages.

A player who wins a reward gets the version that existed at that moment, even if the
file changes before they claim it.

### `item`

A list under `items`. Each entry is either:

- `material`, with optional `amount` (up to one stack) and `name`; or
- `data`, a Base64 string of a serialized item.

For more than one stack, add more entries. A reward is given whole or not at all.

### `money`

`amount` must be above 0. The currency is set in [`config.yml`](config). See [Vault / Economy](../integrations/vault-economy).

### `command`

A list under `commands`, run by the console. `%player%` becomes the player's name.
Write them without a leading `/`.

If the first command is unknown, the reward stays queued. If a later one is unknown,
earlier commands have already run, so the claim is marked
[stuck](../operations-troubleshooting).

## Invalid files

A file with an error is skipped and reported by `/ezcrates reload` and in the console.
That crate cannot be opened until the file is fixed. Keys are not used up.
