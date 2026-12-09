# Roadmap

## Current baseline
- Java 21 and Paper 1.21+.
- Paper, BungeeCord and Velocity modules.
- Source AnticheatVolt branding, resource paths, commands, permissions and proxy message namespace.
- Original attribution retained in `NOTICE.md`.

## Remaining engineering work
1. Replace the legacy version-specific packet/NMS layer with a maintained packet abstraction.
2. Add movement prediction and scenario-based unit tests before changing detection thresholds.
3. Expand combat and building checks with deterministic trace tests.
4. Introduce configurable violation levels and staged punishments with unit tests.
5. Add a staff panel and persistent violation/sanction history with schema migrations.
6. Add a CI smoke test that exercises plugin initialization against a supported Paper test environment.
7. Validate startup and behavior on live Paper, BungeeCord and Velocity installations.

A build passing in CI is not evidence that all checks are cheat-proof or that runtime integration has been validated.
