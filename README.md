# Source AnticheatVolt

Source AnticheatVolt is a server-side anti-cheat for **Paper 1.21.11+** and **Java 21**, with a companion proxy module for **Velocity**.

## Supported platforms

| Component | Support |
| --- | --- |
| Minecraft server | Paper 1.21.11; newer versions only after their protocol adapter is explicitly added and verified |
| Java | 21 |
| Proxy | Velocity |
| Build system | Gradle wrapper |
| Scheduler | Paper scheduler API |

Older server versions and other server platforms are not supported. Unknown protocol versions fail closed at startup; a newer Minecraft release is not assumed compatible until its adapter is included.

## Project modules

- `common`: shared API, checks, configuration, storage and proxy messaging.
- `spigot`: Paper integration, commands, events and platform adapters.
- `velocity`: Velocity companion.
- `common:integrations:litebans` and `common:integrations:advancedban`: optional punishment integrations.
- `common:integrations:viaversion`: optional protocol compatibility integration.
- `spigot:integrations:essentials` and `spigot:integrations:worldguardv7`: optional Paper integrations.

Optional integrations are used only when their corresponding plugin is installed.

## Installation

1. Download the Paper jar and place it in the server's `plugins` directory.
2. Start Paper once to generate `plugins/SourceAnticheatVolt/`.
3. Configure the checks in the generated `modules/` directory and review `config.yml` and `bans.yml`.
4. If using a proxy, install the Velocity companion jar on the proxy. Install the Paper jar on each backend that should run detections.
5. Restart the server/proxy after changing configuration.

Install the Velocity companion on the Velocity proxy.

## Secure Paper ↔ Velocity messaging

When Paper backends and the Velocity companion communicate over the internal `sourcevolt:anticheatvolt` channel, configure a shared secret on **every** participating instance:

1. Generate a unique secret, for example with `openssl rand -hex 32`.
2. Set the exact same value in `plugins/SourceAnticheatVolt/config.yml` on each Paper backend and on Velocity.
3. Keep the secret private. Do not commit it, post it in logs, or give it to players.
4. Restart Paper and Velocity.

The protocol uses HMAC-SHA256, a timestamp freshness window, a random nonce, constant-time MAC comparison, payload bounds and replay rejection. If the secret is missing, too short or mismatched, internal cross-server messages are rejected (fail closed). Configure the secret before expecting proxy alerts, reports, punishment synchronization or client-mod forwarding to work. Use a different secret for unrelated networks.

## Commands

The main command is `/volt`. Moderation commands use the Source AnticheatVolt namespace:

- `/volt-report`
- `/volt-ban` and `/volt-unban`
- `/volt-kick`
- `/volt-mod`
- `/volt-lang`
- `/volt-clearchat` and `/volt-lockchat`
- `/volt-warn`

The proxy command is `/volt`.

## Permissions

- `volt.*`: administrator permission group.
- `volt.admin`: administrative command access.
- `volt.alert`: receive detection alerts.
- `volt.check`: inspect checks.
- `volt.managecheat`: manage checks.
- `volt.report`, `volt.ban`, `volt.unban`, `volt.kick`, `volt.warn`: moderation actions.
- `volt.bypass.all` and `volt.bypass.<check>`: detection bypass permissions.

Additional per-feature permissions are documented in the generated `config.yml`.

## Configuration and storage

- Main configuration: `plugins/SourceAnticheatVolt/config.yml`
- Ban configuration: `plugins/SourceAnticheatVolt/bans.yml`
- Warning configuration: `plugins/SourceAnticheatVolt/warns.yml`
- Detection modules: `plugins/SourceAnticheatVolt/modules/`
- Language files: `plugins/SourceAnticheatVolt/lang/`

Back up the complete plugin data folder before updating. The bundled configuration resources live in `common/resources/assets/sourceanticheatvolt`; detection-specific settings live in `common/resources/modules`.

## Build and tests

Use JDK 21 and the included Gradle wrapper:

```bash
./gradlew clean build
```

Windows:

```powershell
.\gradlew.bat clean build
```

Run shared and Paper collision regression tests with:

```bash
./gradlew :common:test :spigot:test
```

GitHub Actions builds all modules and packages `SourceAnticheatVolt.zip` with the Paper and Velocity jars, this README and `NOTICE.md`. A separate Paper 1.21.11 and Velocity 3.4.0 runtime smoke workflow starts clean servers, verifies plugin enablement and checks the generated Paper config keeps staged punishments and shadow prediction disabled.

## Runtime verification

CI now starts clean Paper 1.21.11 and Velocity 3.4.0-SNAPSHOT servers and verifies plugin enablement. These startup smokes do not replace live gameplay tests: still verify alerts, movement/combat checks, packet timing, Velocity messaging under load and each enabled punishment integration. The Paper movement collision resolver uses Paper's native hypothetical-bounding-box collision query for block shapes, collidable entities and world border, with bounded Y/X/Z sweeps and no chunk loading. It remains a collision primitive, not a complete vanilla-equivalent movement simulator: step-up, piston/vehicle mechanics and several special movement states still need implementation and live validation. Optional `movement.prediction.shadow.enabled` mode captures Paper input/environment snapshots and bounded prediction residuals for calibration only; it is disabled by default and never alerts or punishes. Admins can inspect a player's sample count, mean residual and p95 residual with `/volt debug <player> movement` (or `/volt debug movement` for themselves). Nearby place/break/explosion/piston/fluid/burn/fade/form/growth/spread changes are journaled only for players whose chunk Paper has actually sent; tracked entity lifecycle/movement/pose snapshots (including player hitboxes, velocity and on-ground state) use Paper's per-viewer tracker. Both are stored in bounded per-player journals with up to 2 seconds of retention (2,048 entries by default; heavy event churn may evict older samples sooner); this is not full chunk replication. Latency rewind prefers server-timestamped final Paper PlayerMoveEvent destinations and is capped at 2 seconds. Reach now uses the attacker's rewound movement sample and the target's per-viewer historical hitbox when available; AirPlace now checks historical target and neighboring block states when available; remaining block-interaction checks still need integration. The Scaffold Rise heuristic now consumes Paper-confirmed placement events and looks for repeated vertical placements directly beneath the player; regression fixtures cover ordinary bridging, grounded placements, isolated jumps and long gaps. It remains a warning/evidence signal that requires live false-positive calibration. The Netty ingress path applies a Bukkit-free preflight policy before forwarding malformed movement coordinates/rotations, invalid block-use faces/hit vectors, malformed entity-interaction payloads and out-of-range hotbar slots. Packet inspection is size-bounded, avoids an unnecessary second inbound buffer copy, and caps queued per-player inbound/outbound inspection callbacks at 512; excess observer work is skipped while the original server packet flow is preserved. Block queries now use Minecraft floor semantics for negative coordinates, bounding-box block enumeration covers fractional boundaries with a hard volume limit, block-type exclusion checks use true any-match semantics, and ray/hitbox intersections use a bounded slab calculation. Gameplay checks execute on the Paper entity scheduler; off-thread entity work is dispatched through that scheduler, while already-main-thread calls remain immediate. The legacy `PacketPreReceiveEvent` is dispatched after forwarding and its cancellation only suppresses the follow-up anticheat notification; it cannot cancel Paper's processing of the original packet. This preflight is deliberately not a substitute for full predictive movement simulation or a complete packet-policy engine.


See [the live integration, load and false-positive validation matrix](docs/VALIDATION.md) for the Paper + Velocity scenarios and release gate.

## Evidence and staged punishments

Eligible detection candidates are retained in a bounded per-player, per-check evidence ledger with confidence, severity, proof excerpts and an exponentially decaying session VL. This ledger is separate from the legacy persisted warning counters and is cleared when the player session ends.

Automatic kick, auto-ban and setback actions require the opt-in setting `punishments.staged.enabled: true`. The setting defaults to **false**. Keep it disabled while collecting legitimate-play traces and measuring false positives; a successful build or synthetic test is not sufficient calibration evidence.

## Privacy and network behavior

The project does not include telemetry. Webhooks, database connections and optional integrations perform network operations only when configured by the administrator. The McLeaks and VPN/IP reputation checks are disabled by default; enabling either check sends the relevant player UUID or IP address to its external service. MySQL driver retrieval is conditional on MySQL storage being enabled and is size-bounded to 16 MiB before checksum verification.

## Credits and licensing

Source AnticheatVolt preserves the original authorship and license notices. See [NOTICE.md](NOTICE.md).
