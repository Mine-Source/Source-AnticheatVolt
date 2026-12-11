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
- Detection modules: `plugins/SourceAnticheatVolt/modules/`\n- Local IP intelligence: `plugins/SourceAnticheatVolt/vpn-intelligence/`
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

CI starts clean Paper 1.21.11 and Velocity 3.4.0-SNAPSHOT servers and verifies that the plugin enables on both. The automated tests cover code behavior and startup, not a live player session.

- **Collision:** Paper's native hypothetical-box query covers block shapes, collidable entities and world border. Movement is swept in bounded substeps, unloaded chunks are never loaded, and a 0.6-block step-up is attempted only when grounded and when it improves horizontal travel. This is not yet a vanilla-equivalent movement engine.
- **Shadow movement:** optional `movement.prediction.shadow.enabled` captures Paper input/environment snapshots and bounded residuals for calibration. Ground drag/acceleration use vanilla friction normalization. It is disabled by default and never alerts or punishes. Samples are limited to one per player/world tick.
- **Per-player replication:** nearby place/break/multi-place, explosion, piston, fluid, burn, fade, growth, spread, entity-driven block changes, leaf decay and sponge absorption retain full serialized BlockData. Paper-tracked entity snapshots retain position, hitbox, velocity, on-ground and pose changes. Block changes are recorded only for same-world viewers within 32 blocks whose chunk Paper has already sent; each event is capped at 512 coordinates. Per-viewer chunk load/unload boundaries are journaled per chunk; rewind never carries a pre-boundary block state across a fresh client chunk baseline. Capacity eviction is tracked per block/chunk and falls back to unknown when its bounded ambiguity index overflows. Each player's journal is bounded to 2,048 entries and 2 seconds, with bounded entity baselines. This is event-driven history, not a full chunk snapshot or complete world replication.
- **Latency:** rewind uses server monotonic timestamps and a conservative half-RTT estimate from server ping, capped at 1 second one-way. Reach requires matching historical attacker movement (including pose-specific eye height) and target hitbox; incomplete history is skipped instead of mixing live and historical geometry. AirPlace consults historical target/neighbors when available and now correctly cancels a suspicious placement when its setback gate is enabled.
- **Evidence and diagnostics:** `/volt debug [player] movement` shows shadow sample count, residual statistics, RTT rewind estimate and journal occupancy. `/volt debug [player] violations` shows per-check decaying VL, confidence and retained proof excerpts. Evidence is session-scoped and bounded.
- **Detection status:** Scaffold Rise remains a warning/evidence signal pending live false-positive calibration. Other movement, combat, inventory and interaction thresholds also require legitimate-play traces before automatic enforcement.

The Netty ingress path applies a Bukkit-free preflight policy before forwarding malformed movement coordinates/rotations, invalid block-use faces/hit vectors, malformed entity-interaction payloads and out-of-range hotbar slots. Packet inspection is size-bounded, avoids an unnecessary second inbound buffer copy, and caps queued per-player inbound/outbound inspection callbacks at 512; excess observer work is skipped while the original server packet flow is preserved. Block queries use Minecraft floor semantics for negative coordinates, bounding-box block enumeration covers fractional boundaries with a hard volume limit, block-type exclusion checks use true any-match semantics, and ray/hitbox intersections use a bounded slab calculation. Gameplay checks execute on the Paper entity scheduler; off-thread entity work is dispatched through that scheduler, while already-main-thread calls remain immediate. The legacy `PacketPreReceiveEvent` is dispatched after forwarding and its cancellation only suppresses the follow-up anticheat notification; it cannot cancel Paper's processing of the original packet.

See [the live integration, load and false-positive validation matrix](docs/VALIDATION.md) for the Paper + Velocity scenarios and release gate.

## Evidence and staged punishments

Eligible detection candidates are retained in a bounded per-player, per-check evidence ledger with confidence, severity, proof excerpts and an exponentially decaying session VL. This ledger is separate from the legacy persisted warning counters and is cleared when the player session ends.

Automatic kick, auto-ban and setback actions require the opt-in setting `punishments.staged.enabled: true`. The setting defaults to **false**. Keep it disabled while collecting legitimate-play traces and measuring false positives; a successful build or synthetic test is not sufficient calibration evidence.

## Privacy and network behavior

The project does not include telemetry. Webhooks, database connections and optional integrations perform network operations only when configured by the administrator. The McLeaks check is disabled by default and contacts its external service only when enabled. VPN, Tor-exit and hosting reputation is matched locally; an optional background updater downloads public IP-range feeds without transmitting player addresses. Hosting membership alone never triggers sanctions. The VPN Checker special is disabled by default. See [IP Intelligence sources, licensing and configuration](docs/IP_INTELLIGENCE.md). MySQL driver retrieval is conditional on MySQL storage being enabled and is size-bounded to 16 MiB before checksum verification.

## Credits and licensing

Source AnticheatVolt preserves the original authorship and license notices. See [NOTICE.md](NOTICE.md).
