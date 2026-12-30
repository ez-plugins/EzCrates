# Changelog

All notable changes to EzCrates are documented here.

Format follows [Keep a Changelog](https://keepachangelog.com/en/1.0.0/).
Versions follow [Semantic Versioning](https://semver.org/spec/v2.0.0.html).
Release tags use the `v` prefix (e.g. `v1.0.0`).

---

## [Unreleased]

## [1.0.0]

The first release.

### Added

- Support for Paper and Folia 1.21+ on Java 21+. Money rewards on Folia need
  VaultUnlocked.
- Crate blocks that open on right-click, with weighted item, command and money rewards.
- Virtual and physical keys, with `/ezcrates give` and `giveall`.
- Anti-dupe protection: every physical key has a unique ID that works once, and staff
  with `ezcrates.notify.dupe` are told about copies.
- In-game editor: `/ezcrates create` and `/ezcrates edit`, with the
  `ezcrates.editor.commands` permission for command rewards.
- Admin hub on crate blocks: right-click as an admin to edit rewards and appearance,
  remove or change the block, and duplicate, delete or create crates. Sneak with
  right-click still opens the crate; `editor.open-on` in `config.yml` changes this.
- Opening log with `/ezcrates log`.
- Floating crate displays with the crate name and reward count, with PlaceholderAPI
  support.
- PlaceholderAPI placeholders for keys, waiting rewards, openings and crate details.
- Reward preview with odds on left-click.
- `economy.currency` setting to pay money rewards in an EzEconomy currency.
- Claim queue with `/ezcrates claim`, and `stuck`, `retry` and `resolve` for admins.
- SQLite storage, with optional MySQL.
- Animated opening menus (`roulette`, `shuffle`, `reels`) and 11 particle presets around
  the crate, on by default, with `/ezcrates preview`.
