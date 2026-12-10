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
- Added a deterministic, platform-independent movement integrator with explicit input/environment snapshots, vanilla-normalized ground friction/acceleration, configurable ground/air/water/climb parameters, collision-resolver boundary and finite-value validation. Movement history records final Paper destinations, cancellations, join/teleport baselines and timestamped pose-specific eye heights; stale frames cannot clear a newer world timeline. Paper collision resolution uses native hypothetical-bounding-box queries for actual block shapes, collidable entities and world border, bounded substeps, unloaded-chunk refusal and a tested 0.6-block step-up attempt. The model still lacks full vanilla parity for pistons, vehicles and special movement states, and is not an active enforcement check.
- Added a bounded per-player world journal (up to 2 seconds, 2,048 changes plus bounded entity baselines) for complete serialized BlockData and Paper-tracked entity position, hitbox, velocity, on-ground and pose changes. It records place/break/multi-place, explosions, piston chains, fluid flow, burn/fade/form/grow/spread and entity lifecycle/tracking changes. Block snapshots are limited to chunks already sent to the viewer, same-world players within 32 blocks, and 512 unique changes per event. The journal is isolated per player's compensated world and cleared on lifecycle/world transitions; it is not a full chunk/packet replication engine.
- Latency rewind uses server-owned monotonic timestamps and a conservative half-RTT estimate (maximum 1-second one-way rewind within the 2-second journal retention). Reach requires a paired historical attacker frame and per-viewer target hitbox, including pose-specific eye height, and skips incomplete pairs rather than mixing live and rewound state. AirPlace consults historical target/neighbor block states when available. Client-provided timestamps are never used.
- Added an opt-in Paper shadow-prediction adapter using Paper's current movement input, movement attributes, potion state, fluid/climb state, support-block slipperiness and native collision query. It records bounded prediction residuals only; it does not alert or punish and is disabled by default.
- Replaced the pitch/slot-based Scaffold Rise heuristic with a conservative sequence analyzer fed by Paper-confirmed block-placement events. It requires repeated upward placements directly beneath the player and has regression fixtures for bridging, grounded placements, isolated jumps and long gaps; it remains warning/evidence-only pending live calibration.
- Added a bounded per-check evidence ledger with confidence, severity, proof truncation, evidence retention and exponential VL decay. Admins can inspect shadow movement residuals/RTT/journal occupancy with `/volt debug [player] movement`, and per-check VL/confidence/proof with `/volt debug [player] violations`. Existing warn counters remain for compatibility. Automatic kick, auto-ban and setback processing additionally requires `punishments.staged.enabled: true`; default false.
- Fixed timed-cache cleanup so expired values are actually removed, with race-aware timestamp handling and regression tests.
- Corrected AntiKnockback activation and environmental bypass logic, accepted valid negative velocity values, bounded observation tasks and guarded invalid prediction math; corrected Timer averages for missing samples and retained fractional precision.
- Bounded asynchronous VPN reputation lookups.
- Entity-bound tasks use Paper's entity scheduler for off-thread dispatch, with main-thread immediacy preserved and retired-entity cleanup honored.
- CI verifies unsupported platform integrations are absent and builds/tests on Java 21.
- Startup enforces the Paper 1.21.11 minimum and fails closed for unknown protocol versions; packet-rate analysis avoids waiting for account-storage I/O on the server thread, handles missing items/TPS data safely, prevents repeated FastEat refunds and caps regen rollback work.

## Remaining engineering work

1. **Packet policy migration:** move only checks that can be evaluated from immutable packet snapshots into a pre-Paper policy stage. Never block a Netty event loop waiting for Bukkit or a player/entity scheduler. Keep context-dependent checks on the entity scheduler.
2. **Movement simulation:** improve the current Paper shadow adapter into a validated vanilla-equivalent predictor. Add exact support for step-up, pistons, vehicles, levitation, elytra/riptide and other special states; verify input timing, attributes, effects and surface physics against live traces. Keep it shadow-only until residual distributions are stable.
3. **World replication:** extend the event-driven per-player journal with chunk baselines, all redstone/physics/plugin-driven block mutations and richer entity attributes/pose metadata. The current journal records complete BlockData for supported lifecycle events and entity position/hitbox/velocity/on-ground/pose snapshots, with sent-chunk filtering, a 32-block viewer window and a 512-change per-event cap. Preserve bounds and add full chunk-boundary, untrack and memory-pressure integration tests.
4. **Latency compensation:** extend the capped half-RTT server-time rewind from Reach/AirPlace to remaining block, combat and interaction checks. Add packet ordering/jitter handling and explicit unknown-history behavior without trusting client clocks.
5. **Detection calibration:** calibrate remaining movement, combat, inventory and interaction checks using recorded legitimate-play traces and adversarial fixtures. Scaffold Rise is experimental and disabled by default; the shadow movement predictor is telemetry only. Document false-positive rates per check.
6. **Violation model:** add configurable review thresholds, persistence/export policy and cross-session evidence retention if required. Session-scoped per-check evidence/VL and read-only moderator inspection commands are implemented. Keep automatic punishments disabled by default.
7. **Validation:** add packet-parser fuzzing and reproducible multi-player server load tests; run gameplay integration and false-positive collection on actual Paper 1.21.11 + Velocity deployments. CI now covers concurrent journal readers/writer, 100,000-change bursts and clean Paper/Velocity startup, but does not simulate real player gameplay or measure server MSPT/false-positive rates.

A successful CI build proves compilation and automated tests only. It does not prove cheat-proof behavior, false-positive safety, or live-server compatibility. Do not deploy or advertise this project as a completed production anticheat until the remaining work and runtime validation are complete.
