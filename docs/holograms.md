---
title: Crate displays
nav_order: 5
---

# Crate displays

Every placed crate has floating text above it with the crate's name and how many
rewards it holds. It appears within a second of placing the crate, and goes when the
crate is removed. The text is never saved with the world.

## Settings

Set defaults for all crates in `config.yml`, or override them in a crate file.

```yml
hologram:
  enabled: true
  height: 1.3
  lines:
    - "<bold><crate></bold>"
    - "<white><rewards></white> <gray>rewards to win"
    - "<yellow>Right-click</yellow> <gray>to open"
```

| Key | Default | Description |
| :--- | :--- | :--- |
| `enabled` | `true` | Whether to show the text |
| `height` | `1.3` | Blocks above the bottom of the crate block (0 to 10) |
| `lines` | see above | [MiniMessage](https://docs.advntr.dev/minimessage/format.html) lines |

In a line, `<crate>` is the crate's display name and `<rewards>` its number of rewards.
`/ezcrates reload` applies changes.

## PlaceholderAPI

With PlaceholderAPI installed, lines may use any placeholder, including
[the EzCrates ones](integrations/placeholderapi):

```yml
hologram:
  lines:
    - "<bold><crate></bold>"
    - "<gray>Your keys: <white>%ezcrates_keys_vote%"
```

A display with a placeholder is personal: each player within 32 blocks sees their own
values. Values refresh once a second.
