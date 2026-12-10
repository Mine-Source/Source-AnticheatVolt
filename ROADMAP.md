# Roadmap

## Supported baseline

- Paper 1.21.11 and Java 21; newer versions require an explicit, verified protocol adapter.
- Velocity as the only supported proxy.
- Gradle wrapper build; Paper scheduler API only.
- Original attribution and license notices retained in `NOTICE.md`.

## Completed hardening baseline

- Authenticated Paper ↔ Velocity internal messaging with replay protection and bounded payloads.
- Velocity ingress origin validation and bounded Netty packet inspection.
- Bukkit-free malformed-packet preflight for movement, block use, entity use and held slots.
- Packet serializer bounds and malformed-input handling.
- Event and detection dispatch indexing, listener cleanup and regression coverage.
- Corrected block-coordinate flooring, block matching, hitbox intersection and ray/AABB geometry.
- Added bounded per-player short-lived block rollback overlays, invalidated stale cached blocks when overlays are registered/expired, and clear the overlay on world changes. This is a limited compensation layer, not full world replication.
- Added a deterministic, platform-independent movement integrator with explicit input/environment snapshots, configurable ground/air/water/climb parameters, collision-resolver boundary and finite-value validation. Added a fixed-capacity authoritative movement history that records final Paper move outcomes, ignores stale frames, and clears on disconnect/world change. A Paper resolver now uses the server's native hypothetical-bounding-box collision query, covering actual block shapes, collidable entities and world border; it sweeps in bounded substeps and does not load chunks. It does not yet model entity collisions, step-up, pistons, vehicles, or all vanilla movement branches, and is not yet wired as an active enforcement check.
- Added a bounded per-player world replication journal (up to 2 seconds of retention, 2,048 entries by default; high event churn can evict older samples sooner) for nearby block changes and Paper entity movement/spawn/track/untrack/teleport/death snapshots. It is isolated per player's compensated world and cleared on lifecycle/world transitions. It is not yet a complete packet/chunk replication engine or a full historical world view.
- Latency rewind now prefers server-timestamped final Paper PlayerMoveEvent destinations and caps rewind to 2 seconds; legacy location history remains a fallback. Client-provided timestamps are never used.
- Added an opt-in Paper shadow-prediction adapter using Paper's current movement input, movement attributes, potion state, fluid/climb state, support-block slipperiness and native collision query. It records bounded prediction residuals only; it does not alert or punish and is disabled by default.
- Replaced the pitch/slot-based Scaffold Rise heuristic with a conservative sequence analyzer fed by Paper-confirmed block-placement events. It requires repeated upward placements directly beneath the player and has regression fixtures for bridging, grounded placements, isolated jumps and long gaps; it remains warning/evidence-only pending live calibration.
- Added a bounded per-check evidence ledger with confidence, severity, proof truncation, evidence retention, and exponential VL decay. Existing warn counters remain for compatibility. Automatic kick, auto-ban and setback processing now additionally requires `punishments.staged.enabled: true`; the default is false until calibration.
- Fixed timed-cache cleanup so expired values are actually removed, with race-aware timestamp handling and regression tests.
- Corrected AntiKnockback activation and environmental bypass logic, accepted valid negative velocity values, bounded observation tasks and guarded invalid prediction math; corrected Timer averages for missing samples and retained fractional precision.
- Bounded asynchronous VPN reputation lookups.
- Entity-bound tasks use Paper's entity scheduler for off-thread dispatch, with main-thread immediacy preserved and retired-entity cleanup honored.
- CI verifies unsupported platform integrations are absent and builds/tests on Java 21.
- Startup enforces the Paper 1.21.11 minimum and fails closed for unknown protocol versions; packet-rate analysis avoids waiting for account-storage I/O on the server thread, handles missing items/TPS data safely, prevents repeated FastEat refunds and caps regen rollback work.

## Remaining engineering work

1. **Packet policy migration:** move only checks that can be evaluated from immutable packet snapshots into a pre-Paper policy stage. Never block a Netty event loop waiting for Bukkit or a player/entity scheduler. Keep context-dependent checks on the entity scheduler.
2. **Movement simulation:** integrate the new deterministic simulator with a Paper 1.21.11 collision resolver and authoritative snapshots for effects, attributes, surfaces, fluids, vehicles, sprint/sneak and special movement. Model supported movement mechanics explicitly and test normal, edge-case and adversarial traces before changing thresholds.
3. **World replication:** maintain bounded per-player snapshots of relevant block/entity changes, with explicit expiry, world/connection lifecycle cleanup and tests for ordering, chunk changes and memory limits.
4. **Latency compensation:** account for measured ping and packet timing without allowing client-controlled timestamps or unbounded rewind windows to influence authoritative state.
5. **Detection calibration:** modernize movement, combat, inventory and interaction checks using recorded legitimate-play traces and adversarial fixtures; document false-positive tradeoffs per check.
6. **Violation model:** add structured evidence, confidence, per-check violation levels, decay and staged sanctions. Keep automatic punishments disabled by default until the evidence and policy are validated.
7. **Validation:** add parser fuzzing, concurrency/race and load tests, then smoke-test startup and behavior on actual Paper 1.21.11+ and Velocity installations.

A successful CI build proves compilation and automated tests only. It does not prove cheat-proof behavior, false-positive safety, or live-server compatibility. Do not deploy or advertise this project as a completed production anticheat until the remaining work and runtime validation are complete.
