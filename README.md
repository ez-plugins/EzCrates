# EzCrates

[![CI](https://github.com/ez-plugins/EzCrates/actions/workflows/ci.yml/badge.svg)](https://github.com/ez-plugins/EzCrates/actions/workflows/ci.yml)
[![License](https://img.shields.io/github/license/ez-plugins/EzCrates)](LICENSE)

EzCrates is a crate plugin for Paper and Folia. It is built so that a reward is not
lost or given twice: the key is taken and the reward is recorded in one step, and
anything that cannot be handed out waits in a claim queue.

## Key Features

- **In-game editor** — make a crate with `/ezcrates create <id>`, without editing files,
  and manage it by right-clicking it as an admin.
- **Reward preview** — left-click a crate to see every reward and its chance.
- **Floating crate displays** with the name and reward count, and PlaceholderAPI support.
- **Claim queue** for full inventories, disconnects and restarts.
- **Virtual and physical keys**, with `give` and `giveall`.
- **Anti-dupe protection** — each physical key works once, and staff are alerted to copies.
- **Item, command and money rewards**, with weighted odds. Money goes through Vault,
  with an optional EzEconomy currency.
- **Opening animations**: three menu styles and 11 particle presets around the crate.
- **One YAML file per crate**; a broken file disables only that crate.
- **SQLite** by default, **MySQL** optional (not yet tested against a live server).

## Compatibility

- **Java:** 21+
- **Server software:** Paper, Folia
- **Plugin API baseline:** 1.21
- **Optional:** Vault with an economy such as [EzEconomy](https://modrinth.com/plugin/ezeconomy), PlaceholderAPI.
  On Folia, use [VaultUnlocked](https://modrinth.com/plugin/vaultunlocked) as Vault.

## Installation

1. Put the EzCrates jar in your server's `plugins/` directory.
2. Start the server.
3. Look at a block and run `/ezcrates set example`.
4. Run `/ezcrates give <your name> example 1` and right-click the block.

The example crate has a money reward and needs Vault and an economy. See
[Getting Started](docs/overview-installation.md).

## Documentation

- [Getting Started](docs/overview-installation.md)
- [In-game Editor](docs/editor.md)
- [Commands](docs/commands.md)
- [Permissions](docs/permissions.md)
- [Crate Displays](docs/holograms.md)
- [config.yml](docs/config/config.md)
- [Crate files](docs/config/crates.md)
- [Vault / Economy](docs/integrations/vault-economy.md)
- [PlaceholderAPI](docs/integrations/placeholderapi.md)
- [Opening Log](docs/opening-log.md)
- [Operations & Troubleshooting](docs/operations-troubleshooting.md)
- [Developer Guide](docs/development-collaboration.md)

## Build from Source

```bash
./mvnw -B package
```

Building needs JDK 25. The jar is written to `target/`.

## Support

Open a GitHub issue with your server software and version, Java version, EzCrates
version, and the relevant crate file and log lines.

## License

EzCrates is licensed under the **MIT License**. See [`LICENSE`](LICENSE).
