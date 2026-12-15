# Roadmap

## Supported baseline

- Paper 1.21.11 and Java 21; newer versions require an explicit, verified protocol adapter.
- Velocity as the only supported proxy.
- Gradle wrapper build; Paper scheduler API only.
- Original attribution and license notices retained in `NOTICE.md`.

## Implemented engineering baseline

- Authenticated Paper ↔ Velocity internal messaging with replay protection, freshness validation and bounded payloads; Velocity rejects player-originated internal-channel messages.
- Bounded Netty packet inspection and Bukkit-free ingress preflight for malformed movement, block-use, entity-use and held-slot payloads. Inspection gaps are propagated as unknown observations rather than silently treated as legitimate behavior.
- Packet serializer bounds and malformed-input handling, including strict UTF-8, numeric-width validation, enum checks, NBT error propagation and bounded arrays/strings.
- Event and detection dispatch indexing, listener cleanup, validated handler signatures and regression coverage.
- Corrected block-coordinate flooring, block matching, hitbox intersection, nearest-point reach geometry and bounded ray/AABB intersection.
- Bounded per-player short-lived block rollback overlays, invalidated stale cached values when overlays are registered/expired, and clear the overlay on world changes.
- Deterministic movement integrator with explicit input/environment snapshots, vanilla 0.98 keyboard-input scaling plus the 1.21.11 digital diagonal square correction, ground/air acceleration and friction, collision-resolver boundary and finite-value validation. Paper's shadow adapter uses live movement/sneaking/gravity/jump/step attributes, avoids double-counting the sprint modifier, derives ground support from Paper collision queries, excludes active-item-use and unsupported block-contact frames, consumes server velocity overrides for knockback/plugin impulses, and records bounded residual telemetry only; it does not alert or punish.
- Paper collision resolver uses native hypothetical-bounding-box queries for block shapes, collidable entities and world border, bounded substeps, unloaded-chunk refusal and a grounded 0.6-block step-up attempt. This is a collision primitive, not a complete vanilla movement model.
- Bounded per-player world journal (up to 2 seconds, 2,048 changes plus bounded entity baselines) for supported complete BlockData transitions and Paper-tracked entity position, hitbox, velocity, on-ground and pose changes. It records supported place/break/multi-place, explosion, piston, fluid, burn/fade/form/grow/spread and entity lifecycle/tracking changes.
- Modern 1.18+ chunk-section decoding retains exact global block-state IDs in immutable palette-compressed snapshots. Outbound decoded chunk snapshots are installed into the recipient's bounded per-viewer history. Exact outbound single/multi-block state updates and supported legacy explosion affected-block lists are replayed using packet-entry monotonic timestamps.
- Per-viewer chunk history is bounded by chunk count, memory, update count and age. Unloads, unknown states, malformed/dropped inspection, out-of-order updates, eviction and coverage gaps fail closed; historical lookups do not substitute live world state when viewer-specific coverage is known to be incomplete. Exact Bukkit BlockData reconstruction is available only for explicitly supported matching registries.
- Latency rewind uses server-owned monotonic timestamps and a conservative half-RTT estimate (maximum 1-second one-way rewind within the 2-second journal retention). Reach requires a paired historical attacker frame and per-viewer target hitbox, including pose-specific eye height, and skips incomplete pairs rather than mixing live and rewound state. AirPlace consults historical target/neighbor states and skips unknown coverage.
- Scaffold Rise uses a conservative sequence analyzer fed by Paper-confirmed block-placement events. It remains evidence-only pending live calibration.
- Bounded per-check evidence ledger with confidence, severity, proof truncation, retention and exponential VL decay. Admins can inspect movement telemetry and per-check VL/confidence/proof with `/volt debug` commands. Automatic kick, auto-ban and setback processing additionally requires `punishments.staged.enabled: true`; default false.
- Fixed timed-cache cleanup, AntiKnockback activation/environmental bypass issues, Timer precision, safe packet-analysis fallbacks, single-use FastEat rollback, bounded regen rollback work and bounded optional dependency downloads.
- Entity-bound tasks use Paper's entity scheduler for off-thread dispatch, with main-thread immediacy preserved and retired-entity cleanup honored.
- Startup enforces the Paper 1.21.11 minimum and fails closed for unknown protocol versions. CI verifies unsupported platform integrations are absent and builds/tests on Java 21; clean Paper 1.21.11 and Velocity startup smoke jobs verify plugin enablement.

## Remaining engineering work

1. **Packet policy migration:** gameplay checks that currently receive post-forward packet notifications are not packet cancellation policies. Migrate only checks that can be evaluated from immutable packet snapshots into a pre-Paper policy stage. Never block a Netty event loop waiting for Bukkit or a player/entity scheduler.
2. **Movement simulation:** the supported Paper 1.21.11 survival/adventure ground/air envelope is now modelled and covered by isolated synthetic calibration: cardinal/diagonal input, walk/sprint/sneak, jump and Jump Boost, Speed/Slowness attributes, gravity, step height, native collision queries, observed client momentum and server velocity overrides. Unsupported block contact, active item use, fluids, climbing, vehicles, elytra/riptide, slow falling, levitation and large teleports are excluded. Remaining gaps include long-held jump cooldown/input timing, piston-specific impulses and real vanilla-client traces. Keep prediction shadow-only until real-client evidence and per-check false-positive review are available.
3. **World replication:** broaden mutation coverage to redstone, plugin-driven and remaining physics changes; complete entity attributes/pose metadata; expand protocol registry coverage and legacy/bulk chunk handling. Current chunk baselines cover modern decoded 1.18+ chunk sections only and supported outbound update families. Preserve per-viewer scoping, bounds and fail-closed unknown-state behavior.
4. **Latency compensation:** extend safe server-time rewind to remaining block, combat and interaction checks. Add packet ordering/jitter handling and explicit unknown-history behavior without trusting client clocks.
5. **Detection calibration:** calibrate movement, combat, inventory and interaction checks with recorded legitimate-play traces and adversarial fixtures. Review each check's false-positive rate under multiple clients, ping, jitter, TPS and gameplay states; do not infer effectiveness from synthetic tests.
6. **Violation model:** decide whether cross-session evidence persistence/export is required, and define review thresholds. Current evidence/VL is bounded and session-scoped. Keep automatic punishments disabled by default until thresholds are validated.
7. **Validation:** add packet-parser fuzzing, reproducible multi-player gameplay/load tests and race testing. Run actual Paper 1.21.11 + Velocity deployments with legitimate and modified clients; measure false positives, MSPT, CPU, allocation/GC, memory bounds and packet drops.

## Release gate

A successful build or startup smoke test proves compilation, automated regression coverage or plugin bootstrap only. It does not prove cheat-proof behavior, false-positive safety, gameplay compatibility or acceptable server overhead.

Before production:
- Complete the live matrix in `docs/VALIDATION.md`.
- Preserve and label legitimate, confirmed-abuse and inconclusive traces.
- Review every candidate alert against ping, TPS, effects, vehicle state and historical world/entity coverage.
- Measure p50/p95/p99 MSPT and memory/allocation behavior against an equivalent baseline.
- Keep `punishments.staged.enabled: false` until false-positive review and explicit per-check enforcement approval are complete.

Do not deploy or advertise this project as a completed production anticheat until these release gates have passed.
