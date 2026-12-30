---
title: Getting Started
nav_order: 2
---

# Getting Started

## Compatibility and requirements

- Java 21 or newer
- Paper or Folia, API level `1.21+`
- Spigot and CraftBukkit are not supported

Optional integrations:

- Vault with an economy such as EzEconomy, for money rewards. On Folia, use
  [VaultUnlocked](https://modrinth.com/plugin/vaultunlocked) as Vault
- PlaceholderAPI, for [placeholders](integrations/placeholderapi)

## Installation

1. Stop the server.
2. Put `EzCrates-<version>.jar` in `plugins/`.
3. For money rewards, also install Vault and an economy plugin.
4. Start the server.

On first start the server downloads the SQLite and MySQL drivers, so it needs
access to Maven Central.

## Your first crate

The quickest way is the [in-game editor](editor): `/ezcrates create <id>`. To try the
included example instead, follow these steps.

The first start creates `plugins/EzCrates/crates/example.yml`. It contains a money
reward, so it only opens with an economy installed. To use it without one, remove
the `money` reward and run `/ezcrates reload`.

1. Look at a block, such as a chest, and run `/ezcrates set example`.
2. Give yourself a key: `/ezcrates give <your name> example 1`.
3. Left-click the block to see the rewards, then right-click it to open.

## File layout

- `config.yml` — storage backend
- `crates/<id>.yml` — one crate per file
- `data.db` — keys, claims and crate block locations (SQLite)
