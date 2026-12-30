---
title: In-game Editor
nav_order: 3
---

# In-game Editor

Make and change crates without editing files. Every change is saved and applied at once.

## Your first crate

1. Run `/ezcrates create vote`.
2. Click an item in your own inventory to add it as a reward. You keep the item; a copy
   is added, with its enchantments and other data.
3. Optionally add money or a command with the buttons at the bottom.
4. Click **Give me a test key**.
5. Click **Place this crate**, then right-click a block.
6. Sneak and right-click the block to open it. Left-click it to see the odds.

A new crate is saved once it has its first reward.

## The admin hub

With `ezcrates.admin`, right-click a crate block to manage it. Players without the
permission open the crate as usual.

![Managing a crate in the admin GUI](assets/editor/admin-gui.gif)

| You do this on a crate block | Result |
| :--- | :--- |
| Right-click | The admin hub |
| Sneak and right-click | Opens the crate |
| Right-click holding that crate's key | Opens the crate |
| Left-click | Shows the odds |

To change this, set `editor.open-on` in [`config.yml`](config/config). `/ezcrates edit <id>`
opens the hub without a block, and `/ezcrates edit` shows a list of all crates.

| Hub button | What it holds |
| :--- | :--- |
| Rewards | Add, change and order rewards |
| Appearance | Name, key, animation and floating text |
| This block | Remove the crate block, or put another crate on it |
| Place this crate | Shown when you did not come from a block |
| Manage crates | Duplicate, delete or create a crate |

A crate with a file error, or a block whose crate was deleted, still opens the hub, so
you can see what is wrong and remove the block.

## Rewards

Click an item in your own inventory to add an item reward, or use the buttons for money
and commands. New rewards start with weight 10. Click a reward to change it:

| Button | What it does |
| :--- | :--- |
| Weight buttons | Raise or lower the weight, or type an exact one |
| Move earlier, Move later | Change the order in menus |
| Duplicate | Add a copy after this reward |
| Icon | Choose the item menus show, or go back to the default |
| Name in menus | Type a name; right-click for the default |
| Items | Click your own items to add them; shift-click one to remove it |
| Commands | Add, change or remove commands, without `/`. `%player%` is the winner |
| Amount | Type how much money is paid |
| Delete reward | Shift-click to delete |

A crate keeps at least one reward, and a reward at least one item or command. A reward
already won is not changed by later edits.

## Appearance

Change the crate name, the key item (the item in your hand) and the key name, the opening
animation, particles and duration, and the floating text. Names and text use
[MiniMessage](https://docs.advntr.dev/minimessage/format.html) format. **Default** removes
the setting from the crate file, so the one in `config.yml` applies.

A new key item or name applies to new keys. Keys players already have still work.

## Duplicate and delete

A copy gets the rewards and appearance under a new id. It has its own keys and no blocks.

Deleting moves the file to `plugins/EzCrates/crates/.trash/`. Players' keys and the
placed blocks stay. Keys work again if a crate with the same id is made, so use a new id
unless that is what you want. To restore a crate, move its file back, rename it to
`<id>.yml` and run `/ezcrates reload`.

## Permissions

The editor needs `ezcrates.admin`. Command rewards run as the console, so adding,
changing or copying one also needs `ezcrates.editor.commands`.

Chat answers are not shown to other players; type `cancel` to go back. A crate file with
an error has to be fixed in the file.
