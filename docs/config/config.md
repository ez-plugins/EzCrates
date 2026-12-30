---
title: config.yml
nav_order: 1
parent: Config Reference
---

# config.yml

```yml
storage:
  type: sqlite   # sqlite or mysql (restart required)
  mysql:
    host: localhost
    port: 3306
    database: minecraft
    username: root
    password: ''
economy:
  currency: ""
editor:
  open-on: right-click
hologram:
  enabled: true
  height: 1.3
  lines:
    - "<bold><crate></bold>"
    - "<white><rewards></white> <gray>rewards to win"
    - "<yellow>Right-click</yellow> <gray>to open"
animation:
  gui: roulette
  particles: helix
  duration: 100
```

| Key | Default | Description |
| :--- | :--- | :--- |
| `storage.type` | `sqlite` | `sqlite` stores data in `plugins/EzCrates/data.db` |
| `storage.mysql.*` | see above | Connection used when `type` is `mysql` |
| `economy.currency` | empty | EzEconomy currency for money rewards; see [Vault / Economy](../integrations/vault-economy). Applied by `/ezcrates reload` |
| `editor.open-on` | `right-click` | What opens the [admin hub](../editor) on a crate block: `right-click`, `sneak-right-click` or `"off"` |
| `hologram.*` | see above | Default [crate display](../holograms) for every crate |
| `animation.*` | see above | Default [animations](../animations) for every crate |

Changing storage settings needs a restart; `/ezcrates reload` applies the currency, editor, display and animation settings. Data is not copied between SQLite and MySQL.

MySQL support has not been tested against a live MySQL server yet. Sharing one
database between several servers is not supported.
