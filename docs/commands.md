---
title: Commands
nav_order: 3
---

# Commands

The command is `/ezcrates`, with the alias `/crates`.

Crate blocks need no command: left-click shows the rewards and odds, right-click opens.
For admins, right-click shows the [admin hub](editor) and sneak with right-click opens.
`/ezcrates preview` is for particle effects only.

## Player commands

| Command | Description |
| :--- | :--- |
| `/ezcrates claim` | Receive the rewards waiting for you |
| `/ezcrates keys` | Show your virtual keys |

## Admin commands

| Command | Description |
| :--- | :--- |
| `/ezcrates create <id>` | Make a new crate in the [editor](editor) |
| `/ezcrates edit [id]` | Change a crate in the [editor](editor) |
| `/ezcrates give <player> <crate> [amount] [virtual\|physical]` | Give keys to one player |
| `/ezcrates giveall <crate> [amount] [virtual\|physical]` | Give keys to everyone online |
| `/ezcrates set <crate>` | Turn the block you are looking at into a crate |
| `/ezcrates remove` | Remove the crate you are looking at |
| `/ezcrates preview <preset>` | Play a [particle preset](animations) on the block you are looking at |
| `/ezcrates reload` | Reload the crate files and animation defaults |
| `/ezcrates log [player] [page]` | Show the [opening log](opening-log) |
| `/ezcrates stuck` | List claims cut off during delivery |
| `/ezcrates retry <claim id>` | Put a stuck claim back in the queue |
| `/ezcrates resolve <claim id>` | Close a stuck claim as delivered |

Notes:

- `amount` is 1 to 1000 and defaults to 1. Keys are virtual unless you add `physical`.
- Virtual keys can be given to an offline player who has joined before. Physical keys
  need the player online.
- Each physical key is unique and works once, so physical keys do not stack.
- Physical keys that do not fit in the inventory are added as virtual keys.
- `set`, `remove` and `preview` work on a block within 5 blocks.
- `reload` does not apply storage changes in `config.yml`; restart the server for those.
