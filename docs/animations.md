---
title: Animations
nav_order: 4
---

# Animations

Opening a crate has two parts: a menu that spins and lands on your reward, then
particles around the crate block once the menu closes.

The reward is chosen and saved **before** the menu appears. The menu only shows it.

| What happens during the menu | Result |
| :--- | :--- |
| You close it | The reward is given straight away |
| You leave the server | The reward waits for `/ezcrates claim` |
| The server or plugin stops | The reward waits for `/ezcrates claim` |

Items cannot be taken out of the menu.

## Settings

Set defaults for all crates in `config.yml`, or override them in a crate file.

```yml
animation:
  gui: roulette
  particles: helix
  duration: 100
```

| Key | Default | Description |
| :--- | :--- | :--- |
| `gui` | `roulette` | Menu style, or `none` to give the reward at once |
| `particles` | `helix` | A preset below, `random`, or `none` |
| `duration` | `100` | How long the menu spins, in ticks (20 to 200) |

`/ezcrates reload` applies changes.

## Menu styles

| Style | Looks like |
| :--- | :--- |
| `roulette` | A horizontal strip that slows down under a marker |
| `shuffle` | One prize flickering inside a ring of chasing lights |
| `reels` | Three columns that stop one after another on your reward |

The other icons that roll past are picked using the crate's real weights.

### roulette

![The roulette opening menu](assets/animations/roulette.gif)

### shuffle

![The shuffle opening menu](assets/animations/shuffle.gif)

### reels

![The reels opening menu](assets/animations/reels.gif)

## Particle presets

Look at a block and run `/ezcrates preview <preset>` to try one.

| Preset | Looks like |
| :--- | :--- |
| `helix` | Two strands climbing around the chest |
| `vortex` | A funnel that tightens and lifts into a point |
| `fountain` | Jets arcing out of the lid |
| `nova` | A charge, then a bursting sphere |
| `shockwave` | Rings rolling out along the ground |
| `atom` | Three tilted orbits |
| `beacon` | A pillar of light with a turning halo |
| `meteor` | Falling streaks that splash on landing |
| `cube` | A turning wireframe box closing in |
| `star` | A five-pointed star with flames at its tips |
| `crown` | A crown settling onto the chest |

## Preset gallery

### helix

![The helix preset playing around a crate](assets/animations/helix.gif)

### vortex

![The vortex preset playing around a crate](assets/animations/vortex.gif)

### fountain

![The fountain preset playing around a crate](assets/animations/fountain.gif)

### nova

![The nova preset playing around a crate](assets/animations/nova.gif)

### shockwave

![The shockwave preset playing around a crate](assets/animations/shockwave.gif)

### atom

![The atom preset playing around a crate](assets/animations/atom.gif)

### beacon

![The beacon preset playing around a crate](assets/animations/beacon.gif)

### meteor

![The meteor preset playing around a crate](assets/animations/meteor.gif)

### cube

![The cube preset playing around a crate](assets/animations/cube.gif)

### star

![The star preset playing around a crate](assets/animations/star.gif)

### crown

![The crown preset playing around a crate](assets/animations/crown.gif)

## Menu icons

Item rewards show their first item. Money shows a gold ingot and commands show
paper. A reward can set its own with `icon` and `name`:

```yml
  apple:
    weight: 10
    type: command
    icon: GOLDEN_APPLE
    name: "<yellow>Golden Apple"
    commands:
      - "minecraft:give %player% golden_apple 1"
```

## Adding a preset

1. Add a constant with its shape to `core/animation/ParticlePreset.java`.
2. Give it colours in `bukkit/animation/ChestEffects.java`.
3. Add it to the table above and to the comment in `config.yml`.
4. Record a GIF of it as `assets/animations/<preset>.gif` and add it to the gallery and listings.
