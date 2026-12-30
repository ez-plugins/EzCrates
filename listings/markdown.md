**EzCrates** is a crate plugin for Paper and Folia servers, built to be careful with your players' keys and rewards. Set up weighted crates, hand out virtual or physical keys, and let players see the odds before they open.

## Why EzCrates?

- **One key, one reward.** The key is taken and the reward is recorded in a single step, before the animation plays.
- **Rewards wait for the player.** A crash, a disconnect or a full inventory puts the reward in a claim queue.
- **Odds in plain sight.** The preview menu shows each player the chance of every reward.
- **No YAML required.** Create and edit crates in game, or edit the YAML files if you prefer.

## Features

- Placed crate blocks with a preview menu
- Floating displays with the crate name and reward count
- Weighted rewards: items, commands and [EzEconomy](https://modrinth.com/plugin/ezeconomy) money
- Virtual and physical keys, with give and give-all
- Physical keys are recognised by hidden item data, so a renamed item is never a key
- Instant opening or an opening animation
- In-game crate editor and admin GUI, with reload
- SQLite out of the box, MySQL optional (not yet tested against a live server)
- PlaceholderAPI support
- Opening log, so staff can check who received what

## Admin GUI

Right-click a crate as an admin to edit its rewards and appearance, move it or manage your crates.

![Admin GUI](https://raw.githubusercontent.com/ez-plugins/EzCrates/main/docs/assets/editor/admin-gui.gif)

## Opening animations

**Roulette menu**

![Roulette opening menu](https://raw.githubusercontent.com/ez-plugins/EzCrates/main/docs/assets/animations/roulette.gif)

**Shuffle menu**

![Shuffle opening menu](https://raw.githubusercontent.com/ez-plugins/EzCrates/main/docs/assets/animations/shuffle.gif)

**Reels menu**

![Reels opening menu](https://raw.githubusercontent.com/ez-plugins/EzCrates/main/docs/assets/animations/reels.gif)

**Helix**

![Helix particle animation](https://raw.githubusercontent.com/ez-plugins/EzCrates/main/docs/assets/animations/helix.gif)

**Vortex**

![Vortex particle animation](https://raw.githubusercontent.com/ez-plugins/EzCrates/main/docs/assets/animations/vortex.gif)

**Fountain**

![Fountain particle animation](https://raw.githubusercontent.com/ez-plugins/EzCrates/main/docs/assets/animations/fountain.gif)

**Nova**

![Nova particle animation](https://raw.githubusercontent.com/ez-plugins/EzCrates/main/docs/assets/animations/nova.gif)

**Shockwave**

![Shockwave particle animation](https://raw.githubusercontent.com/ez-plugins/EzCrates/main/docs/assets/animations/shockwave.gif)

**Atom**

![Atom particle animation](https://raw.githubusercontent.com/ez-plugins/EzCrates/main/docs/assets/animations/atom.gif)

**Beacon**

![Beacon particle animation](https://raw.githubusercontent.com/ez-plugins/EzCrates/main/docs/assets/animations/beacon.gif)

**Meteor**

![Meteor particle animation](https://raw.githubusercontent.com/ez-plugins/EzCrates/main/docs/assets/animations/meteor.gif)

**Cube**

![Cube particle animation](https://raw.githubusercontent.com/ez-plugins/EzCrates/main/docs/assets/animations/cube.gif)

**Star**

![Star particle animation](https://raw.githubusercontent.com/ez-plugins/EzCrates/main/docs/assets/animations/star.gif)

**Crown**

![Crown particle animation](https://raw.githubusercontent.com/ez-plugins/EzCrates/main/docs/assets/animations/crown.gif)

## Getting started

1. Put the EzCrates JAR in your server's `plugins/` folder and restart.
2. Create a crate and add its rewards in the editor.
3. Place the crate block and give your players a key.

## Fair use

EzCrates has no real-money store links. Mojang's [Usage Guidelines](https://www.minecraft.net/en-us/usage-guidelines) require server content to suit all ages and name gambling as unsuitable, so think carefully before you sell keys.

## Compatibility

- Paper or Folia 1.21+, Java 21+. Spigot and CraftBukkit are not supported.
- Money rewards need Vault and an economy. On Folia, use [VaultUnlocked](https://modrinth.com/plugin/vaultunlocked) as Vault.
- PlaceholderAPI is optional.

## Commands and permissions

Players have `/ezcrates keys` and `/ezcrates claim`. Admins create, edit and place crates and give keys with `/ezcrates`. See the [commands](https://ez-plugins.github.io/EzCrates/commands) and [permissions](https://ez-plugins.github.io/EzCrates/permissions).

## Links

- [Documentation](https://ez-plugins.github.io/EzCrates/)
- [Source code](https://github.com/ez-plugins/EzCrates)
- [Report an issue](https://github.com/ez-plugins/EzCrates/issues)
- [Discord](https://discord.gg/yWP95XfmBS)

MIT License.
