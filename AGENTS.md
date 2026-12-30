# AGENTS.md — EzCrates Development Guide

Guidance for contributors and coding agents. It applies to the whole repository.

## Goals

- A reward is never lost or given twice.
- Keep Paper and Folia working, with integrations optional.
- Make changes easy to review and test.

## Build & test expectations

- Build with JDK 25; output targets Java 21.
- Before submitting:
  1. `mvn -B package`
  2. `mvn spotless:check` (fix with `mvn spotless:apply`)
  3. run markdownlint on `docs/**/*.md`

## Code quality standards

- `core` has no Bukkit imports.
- No blocking database work on server threads.
- Use entity and region schedulers, not the legacy Bukkit scheduler.
- Add a test for any change to opening, keys or delivery.
- See [the developer guide](docs/development-collaboration.md) for the delivery rules.

## Configuration changes

- Keep existing `config.yml` and crate files working.
- Update the matching page under `docs/` and `CHANGELOG.md`.
