# Milestone 1: research

Date: 2026-12-29. Sources: GitHub issues, developer and listing pages.

**Not done:** no plugin was installed or played. SpigotMC blocked access (HTTP 403), so user reviews there were not read.

## The plugins

| Plugin | Price | Folia | Notes |
| --- | --- | --- | --- |
| [ExcellentCrates](https://nightexpressdev.com/excellentcrates/) | Free | No | Needs the NightCore library plugin |
| [CrazyCrates](https://modrinth.com/plugin/crazycrates) | Free, MIT | Yes | 11 crate types |
| [PhoenixCrates](https://www.phoenixplugins.com/product/phoenix-crates) | €19.99, free Lite (5 crates) | Yes | Claim menu is a €9.99 add-on |

## Three problems EzCrates will solve

### 1. A key is spent without exactly one reward

- [CrazyCrates #949](https://github.com/Crazy-Crew/CrazyCrates/issues/949) (open): spam-clicking takes a key and gives no prize. The reporter blames opening tasks stored per player, so a new opening cancels the old one.
- [ExcellentCrates #354](https://github.com/nulli0n/ExcellentCrates-spigot/issues/354) (open): one held item crate can be batch-opened up to 20 times.
- [ExcellentCrates #292](https://github.com/nulli0n/ExcellentCrates-spigot/issues/292) (closed): cross-server virtual key duplication. The page does not show a verified fix.

**Answer:** take the key and record the reward in one database transaction. Give every opening its own id. Deliver from a claim queue that each entry leaves once.

### 2. Crates break after a save or restart

- [ExcellentCrates #349](https://github.com/nulli0n/ExcellentCrates-spigot/issues/349) (open): saving in the editor turns custom items into empty vanilla items after a reload.
- [CrazyCrates #944](https://github.com/Crazy-Crew/CrazyCrates/issues/944) (open, reported on an old version): placed crate locations are lost after a restart.

**Answer:** store the whole item, validate a file before replacing it, and refuse to open a crate that has a broken reward, without taking the key.

### 3. Odds players cannot trust

- [CrazyCrates #950](https://github.com/Crazy-Crew/CrazyCrates/issues/950) (open): filtered prizes still count in the total, which inflates the last prize's drop rate. Only the issue title and summary were read.

**Answer:** the preview and the picker use the same function over the same list of eligible rewards.

This is the weakest of the three: it rests on one bug, and no user complaint about hidden odds was found.

## Tests this adds to milestone 2

- Spam-click during and just after an opening: one key, one reward.
- Save, reload and restart: every reward item and crate location is unchanged.
- A broken reward keeps the key.
- Shown odds match the picker's weights when some rewards are not eligible.

## Positioning

Folia support and a free claim queue set EzCrates apart from ExcellentCrates and PhoenixCrates respectively. CrazyCrates is free and supports Folia, so against it the case is safety and setup time.
