---
title: Vault / Economy
nav_order: 1
parent: Integrations
---

# Vault / Economy Integration

Money rewards are paid through Vault, so any Vault economy works, including
[EzEconomy](https://modrinth.com/plugin/ezeconomy).

## Folia

The original Vault plugin does not load on Folia. Install
[VaultUnlocked](https://modrinth.com/plugin/vaultunlocked) instead, with an economy
that supports Folia, such as EzEconomy. It also works on Paper.

Tested on Folia 1.21.4 with VaultUnlocked 2.21.1 and EzEconomy 3.4.0.

## Setup

1. Install Vault and your economy plugin.
2. Add a reward with `type: money` to a crate:

```yml
rewards:
  money:
    weight: 30
    type: money
    amount: 250
```

## Choosing the currency

In `plugins/EzCrates/config.yml`:

```yml
economy:
  currency: gem   # empty (the default) means the economy's default currency
```

Run `/ezcrates reload` after changing it.

Vault has no notion of currencies, so a named currency needs EzEconomy with
`multi-currency.enabled: true`. Use the currency's id from
`multi-currency.currencies` in EzEconomy's `config.yml`, with the same capitals.
With another economy, leave the setting empty.

If the currency is not available, `/ezcrates reload` says so, and crates with money
rewards cannot be opened. No key is used, and EzCrates never pays in a different
currency instead. A reward already in the claim queue keeps the currency it was won
in. One won while the setting was empty is paid in the default currency.

## Without an economy

A crate that contains a money reward cannot be opened while no economy is available,
and no key is used. Other crates work as usual.

If a payment is refused by the economy, the reward stays in the claim queue.
