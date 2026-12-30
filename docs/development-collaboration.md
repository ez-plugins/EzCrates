---
title: Developer Guide
nav_order: 8
---

# Developer Guide

## Project architecture

- `src/main/java/.../core/` — crate model, reward picker, storage, claim queue, animation shapes and timing. No Bukkit imports.
- `src/main/java/.../bukkit/` — commands, listeners, configuration and reward delivery.
- `src/main/java/.../bukkit/animation/` — opening menus and particle playback. Shows rewards, never gives them.
- Editor saves go through `CrateFiles`, which only replaces a file with one that loads.
- `src/main/resources/` — default `config.yml`, `plugin.yml` and the example crate.
- `src/test/java/` — JUnit tests for the core and MockBukkit tests for the plugin.

## Local prerequisites

- JDK 25 (the output targets Java 21)
- Maven 3.9+, or the included `./mvnw`

## Build and test

```bash
mvn -B package
mvn spotless:check
```

`mvn spotless:apply` fixes `pom.xml` ordering.

## Rules for changes

- Take the key and record the reward in one transaction.
- Never hand out a claim without first moving it from `PENDING` to `DELIVERING`.
- When it is unknown whether something was given, leave the claim for an admin.
- Keep database work off the server threads.
- Use entity and region schedulers, so Folia keeps working.
- Add a test for any change to opening, keys or delivery.

## Releases

Push a `vX.Y.Z` tag, or run the **Stable Release** workflow with a tag. It builds the
jar, takes the notes from the matching `CHANGELOG.md` section and creates the GitHub
release. Modrinth and Discord are used only when `MODRINTH_TOKEN` and
`EZCRATES_RELEASE_DISCORD_WEBHOOK` are set.

A release created by the workflow does not start other workflows. Run
**Documentation** by hand to publish the site, and publish a release by hand if you
need the GitHub Packages job.
