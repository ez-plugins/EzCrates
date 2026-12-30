---
title: Operations & Troubleshooting
nav_order: 7
---

# Operations & Troubleshooting

## The claim queue

A reward is recorded before it is handed out. It stays queued when the player's
inventory is full, when they are dead or have disconnected, or when the economy
refuses the payment. They receive it with `/ezcrates claim`, and are reminded when
they join.

## Stuck claims

If the server stops in the middle of handing out a reward, EzCrates cannot know
whether the player got it. It does not try again on its own.

1. Run `/ezcrates stuck`.
2. Check the player's inventory or balance.
3. Run `/ezcrates retry <claim id>` if they did not get it, or
   `/ezcrates resolve <claim id>` if they did.

## Copied keys

Every physical key has its own hidden ID, and each ID opens a crate once. Copies of a
key share the ID, so only the first one used works.

Players with `ezcrates.notify.dupe` (operators by default) and the console are told
when:

| Message | Meaning |
| :--- | :--- |
| `already used by ...` | A copy of a spent key was used; the line shows who used and received the original |
| `this server never issued` | The ID is unknown, for example after restoring an older database |
| `without a serial` | The item is marked as a key but has no ID |
| `holds N copies of one key` | Several copies were seen when the player joined or used a key |

The same finding is reported at most once a minute per player. A refused key stays in
the player's inventory; removing it and dealing with the player is up to staff. The
server cannot tell a copy from the original, so whoever uses one first gets the reward.

The copy check looks at the inventory and ender chest, not at chests or other storage.
Copies kept there are refused when used.

## Database backups

Restoring an older database makes keys used since that backup work again, and keys
given since then stop working.

## Troubleshooting

### "This crate is unavailable"

The crate file is missing or has an error. Run `/ezcrates reload` and read the message.

### "This crate needs an economy plugin"

The crate has a money reward. Install Vault and an economy, or remove the reward.

### "Your reward is waiting"

Make room in the inventory, then run `/ezcrates claim`.

### Nothing happens on right-click

Check that the player has `ezcrates.use` and that the block was set with `/ezcrates set`.

## Real money

Do not link crates or keys to real-money store purchases. Mojang's Usage Guidelines
name gambling as unsuitable for servers.
