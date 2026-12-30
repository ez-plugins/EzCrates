---
title: Home
layout: home
nav_order: 1
---

# EzCrates

EzCrates is a crate plugin for Paper and Folia servers. It is built so that a reward
is not lost or given twice: the key is taken and the reward is recorded in one step,
and anything that cannot be handed out waits in a claim queue.

## Highlights

- **In-game editor** — build a crate without editing files.
- **Reward preview** — players can always see the odds.
- **Claim queue** — a full inventory, a disconnect or a restart keeps the reward waiting.
- **Virtual and physical keys** — physical keys are recognised by hidden item data, never by name.
- **Three reward types** — items, console commands and money.
- **Opening animations** — three menu styles and 11 particle presets around the crate.
- **One YAML file per crate** — a broken file disables only that crate and keeps its keys.
- **SQLite or MySQL** — database work runs off the main thread.

> EzCrates is in early development. Left-click a crate to see its odds; right-click it
> to open.

---

## For Server Owners & Admins

| | |
| :--- | :--- |
| [Getting Started](overview-installation) | Install EzCrates and place your first crate |
| [In-game Editor](editor) | Make and change crates in game |
| [Commands](commands) | Player and admin command reference |
| [Opening Log](opening-log) | See who won what |
| [Permissions](permissions) | Permission nodes |
| [Operations & Troubleshooting](operations-troubleshooting) | Claim queue, stuck claims, common issues |

## Configuration Reference

| | |
| :--- | :--- |
| [config.yml](config/config) | Storage backend |
| [Crate files](config/crates) | Keys, rewards and odds |

## Integrations

| | |
| :--- | :--- |
| [PlaceholderAPI](integrations/placeholderapi) | Show keys and waiting rewards |
| [Vault / Economy](integrations/vault-economy) | Money rewards with EzEconomy or another economy |

## For Developers

| | |
| :--- | :--- |
| [Developer Guide](development-collaboration) | Architecture, build workflow, releases |
