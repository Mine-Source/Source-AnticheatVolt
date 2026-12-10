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
- Added a deterministic, platform-independent movement integrator with explicit input/environment snapshots, configurable ground/air/water/climb parameters, collision-resolver boundary and finite-value validation. Added a fixed-capacity movement history that records final Paper PlayerMoveEvent destinations, ignores stale frames, and clears on disconnect/world change. A Paper resolver now uses the server's native hypothetical-bounding-box collision query, covering actual block shapes, collidable entities and world border; it sweeps in bounded substeps and refuses unloaded-chunk movement without loading chunks. It does not yet model step-up, pistons, vehicles or all vanilla movement branches, and is not an active enforcement check.
- Added a bounded per-player world replication journal (up to 2 seconds of retention, 2,048 entries by default; high event churn can evict older samples sooner) for nearby block changes and Paper entity movement/spawn/track/untrack/teleport/death snapshots. It is isolated per player's compensated world and cleared on lifecycle/world transitions. It is not yet a complete packet/chunk replication engine or a full historical world view.
- Latency rewind now prefers server-timestamped final Paper PlayerMoveEvent destinations and caps rewind to 2 seconds; legacy location history remains a fallback. Reach uses retained per-viewer entity hitboxes and AirPlace uses historical target/neighbor block states when available. Client-provided timestamps are never used.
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
2. **Movement simulation:** improve the current Paper shadow adapter into a validated vanilla-equivalent predictor. Add exact support for step-up, pistons, vehicles, levitation, elytra/riptide and other special states; verify input timing, attributes, effects and surface physics against live traces. Keep it shadow-only until residual distributions are stable.
3. **World replication:** extend the event-driven per-player journal with chunk baselines, block-state properties, redstone/physics changes and richer entity attributes, pose and metadata beyond position/hitbox/velocity/on-ground snapshots. Place/break, explosions, piston moves and fluid flows are now recorded only for players whose chunk was actually sent by Paper, within the local 32-block window, with a 512-change per-event cap. Preserve capacity/TTL bounds and add chunk-boundary, untrack, world-change and memory-pressure tests.
4. **Latency compensation:** extend the existing capped server-time rewind from Reach/AirPlace to remaining block, combat and interaction checks. Add one-way timing estimates, packet ordering/jitter handling and explicit unknown-history behavior without trusting client clocks.
5. **Detection calibration:** calibrate remaining movement, combat, inventory and interaction checks using recorded legitimate-play traces and adversarial fixtures. Scaffold Rise is experimental and disabled by default; the shadow movement predictor is telemetry only. Document false-positive rates per check.
6. **Violation model:** connect session-scoped evidence/VL snapshots to moderator tooling, configurable thresholds and review/export workflows. Decide separately whether evidence should persist across sessions. Keep automatic punishments disabled by default.
7. **Validation:** add packet-parser fuzzing, concurrency/race and reproducible load tests; run gameplay integration and false-positive collection on actual Paper 1.21.11 + Velocity deployments. The automated Paper workflow currently verifies clean startup/config bootstrap only, not player gameplay.

A successful CI build proves compilation and automated tests only. It does not prove cheat-proof behavior, false-positive safety, or live-server compatibility. Do not deploy or advertise this project as a completed production anticheat until the remaining work and runtime validation are complete.
