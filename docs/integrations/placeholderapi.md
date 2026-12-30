---
title: PlaceholderAPI
nav_order: 2
parent: Integrations
---

# PlaceholderAPI

Install PlaceholderAPI and restart. EzCrates registers its placeholders itself; there
is nothing to download with `/papi ecloud`.

| Placeholder | Value |
| :--- | :--- |
| `%ezcrates_keys%` | Virtual keys for all crates together |
| `%ezcrates_keys_<crate>%` | Virtual keys for one crate, such as `%ezcrates_keys_vote%` |
| `%ezcrates_pending%` | Rewards waiting in the claim queue |
| `%ezcrates_opened%` | Crates the player has opened |
| `%ezcrates_opened_<crate>%` | Openings of one crate by the player |
| `%ezcrates_crates%` | Number of loaded crates |
| `%ezcrates_name_<crate>%` | Display name of a crate |
| `%ezcrates_rewards_<crate>%` | Number of rewards in a crate |

The last three describe crates and work without a player. The others are empty for
offline players, and for a moment after a player joins. Physical keys are items and are
not counted.

Placeholders can also be used in [crate displays](../holograms).
