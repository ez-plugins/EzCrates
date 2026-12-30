---
title: Opening Log
nav_order: 8
---

# Opening Log

Every opening is stored in the database with the reward that was chosen.

| Command | Shows |
| :--- | :--- |
| `/ezcrates log` | The 10 latest openings |
| `/ezcrates log <player>` | One player's openings |
| `/ezcrates log <player> <page>` | Older entries |
| `/ezcrates log <page>` | Older entries for everyone |

Each line has the time (server time zone), player, crate, reward and state:

| State | Meaning |
| :--- | :--- |
| `given` | The player has the reward, or an admin closed it with `resolve` |
| `waiting` | In the claim queue |
| `unfinished` | Being handed out, or [stuck](operations-troubleshooting) |

The command needs `ezcrates.admin` and also works from the console. Entries are not
removed automatically.
