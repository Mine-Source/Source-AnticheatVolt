# Runtime validation matrix

Automated CI is split into two layers. For local/server trace collection, `movement.prediction.shadow.enabled: true` enables Paper input/environment sampling and stores bounded residual metrics only; it does not affect enforcement and defaults to false. Sampling is restricted to survival/adventure ground/air movement represented by the current model. Flying, gliding, riptiding, vehicles, swimming, water/lava, powdered snow/frozen states, climbing, levitation and slow-falling frames are excluded rather than compared against an incomplete model. Admins can inspect sample count, mean residual and p95 residual using `/volt debug <player> movement` or `/volt debug movement` for themselves. Export the bounded raw sample window with `/volt debug <player> movement export` (or `/volt debug movement export` for themselves); CSV files are written under `plugins/Source AnticheatVolt/movement-traces/`. These aggregates and exports are diagnostic only: the shadow sampler excludes unsupported states and is not a substitute for labelled vanilla/client trace sessions when calibrating a check.



- `Build Source AnticheatVolt`: Java 21 compilation, common and Paper-module unit tests, packaging, and unsupported-platform checks.
- `Paper + Velocity runtime smoke`: downloads Paper 1.21.11 and Velocity 3.4.0-SNAPSHOT through PaperMC Fill v3, verifies SHA-256 checksums, starts clean servers with the built plugins, and asserts that Source AnticheatVolt enables on both platforms. The Paper job also verifies the generated config keeps staged punishments and shadow prediction disabled.

The smoke workflow validates startup and plugin loading only. It does not claim gameplay correctness or false-positive safety.

## Required live Paper + Velocity checks

Run these with automatic kick, auto-ban and setback disabled (`punishments.staged.enabled: false`).

| Area | Scenarios | Expected result |
| --- | --- | --- |
| Collision shapes | Full blocks, slabs, stairs, fences, walls, trapdoors, open doors, scaffolding, honey/slime, waterlogged blocks, half-block step-up and low ceilings | Resolver uses Paper's native collision query for block shapes, collidable entities and world border; bounded 0.6-block step-up only when grounded and horizontal progress improves; no synchronous chunk loads |
| Chunk boundaries | Walk/jump across loaded and unloaded chunk edges; repeat with high ping | No chunk generation/load from prediction; unavailable collision data is treated as unavailable, not as cheating |
| World replication | Place/break/multi-place, explosions, pistons, fluid flow and level changes, burn/fade/form/grow/spread, bonemeal fertilization, farmland moisture and cauldron changes, Paper block-destroy events, entity-driven block changes, leaf decay, sponge absorption, entity spawn/move/pose/track/untrack/teleport/death and velocity changes | Observed block transitions retain full before/after BlockData and are recorded only for same-world viewers who have received the chunk; entity observers retain timestamped hitbox snapshots for tracked viewers; per-viewer chunk load/unload markers scope lifecycle handling but do not establish a block baseline; incomplete or evicted history remains unknown until an observed transition recovers that block; histories expire and clear on lifecycle transitions |
| Latency | 0/50/100/250/500 ms RTT, jitter and short packet-loss bursts | Rewind uses server timestamps and a half-RTT estimate capped at 1 second one-way (journal retention 2 seconds); Reach uses paired historical attacker pose/eye-height and target hitboxes; AirPlace uses historical neighbor blocks when available; client clocks are never used |
| Movement | Walk, sprint, sneak, jump, sprint-jump, ice, soul sand, honey, water, ladders, levitation, jump boost, knockback, elytra, riptide and vehicles | No movement enforcement is enabled from the partial simulator; collect traces for supported survival/adventure ground/air states, and verify unsupported fluid, climbing, levitation, slow-fall, powdered-snow, frozen, vehicle and flight states are excluded rather than scored |
| Scaffold Rise | Ordinary bridging, staircase building, jump placement, tower placement, repeated underfoot placements, low TPS and high ping | Evidence is recorded for review; do not enable sanctions until traces establish acceptable false-positive rates |
| Velocity | 1, 20, 50 and 100 concurrent players; dense entity areas; repeated block updates | Track MSPT, allocation rate, journal sizes and packet queue drops; no unbounded history growth |

## Evidence and false-positive review

For each supported server build, preserve timestamped server logs and anonymized test traces. Label each candidate as legitimate, confirmed abuse or inconclusive. Review confidence and per-check VL with `/volt debug <player> violations`, alongside ping, TPS, world, potion/effect state, vehicle state and relevant block/entity snapshots. Reach must use a paired historical attacker frame (including the eye height for the pose at that timestamp) and target hitbox; incomplete history must skip the sample rather than fall back to live coordinates. Verify standing, sneaking, swimming, sleeping and pose transitions. Do not tune thresholds from a single session or from synthetic fixtures alone.

Before enabling `punishments.staged.enabled`, require repeatable legitimate-play coverage across multiple clients and network conditions, review all false positives, and explicitly approve each check's enforcement threshold. If any scenario is inconclusive, leave automatic actions disabled.

## Load acceptance

Automated regression includes a 100,000-change journal burst and concurrent readers/writer with bounded storage. These are data-structure stress tests, not a Paper server load benchmark. Measure baseline and plugin-enabled MSPT under the same world, player count, entity count and action script. Record p50/p95/p99 MSPT, CPU, allocation/GC rate, journal occupancy and dropped observer work. No numerical overhead claim is made until these measurements are collected on a real Paper + Velocity deployment.


- Latency rewind is world-scoped: timestamped and legacy movement samples from another world are rejected; when no same-world sample exists, the resolver falls back to the current authoritative location.

- Per-viewer entity baselines refresh recency on updates, preventing active entities from being evicted before inactive ones during tracking churn.


## Current replication coverage boundaries

The packet observer records per-viewer `UNLOAD_CHUNK` events using server monotonic timestamps. Historical block queries remain valid before an unload and become unknown after it. A later chunk-send boundary is only a lifecycle marker, not a snapshot, and never clears an evicted coordinate, truncated chunk, or global coverage gap. A block becomes queryable again only when an observed transition for that exact coordinate supplies a trustworthy after-state beyond the gap. Queries that would bridge a gap, including queries that try to use a later transition's before-state, return unknown. Capacity overflow and explicit coverage gaps fail closed. Modern decoded chunk payloads are separately retained in a bounded per-viewer snapshot cache (64 chunks / 8 MiB, 2-second query age). A snapshot is recorded only from the outbound chunk packet for its recipient. Exact single-block and multi-block protocol state IDs are replayed over that baseline at their server timestamps (up to 256 updates per chunk). Unknown IDs, missing update data, out-of-order delivery, update overflow and unloads invalidate the chunk from the ambiguous timestamp; queries before that boundary remain available, while queries at/after it return unknown until a fresh full snapshot arrives. Eviction, world change and disconnect release retained snapshot storage. This path does not yet reconstruct Bukkit `BlockData` strings from protocol IDs.

The isolated 1.18+ chunk-section decoder now derives section count from the receiving player's actual dimension height, handles negative minimum build heights, validates the bounded section payload, and resolves local palette indices to global block-state IDs. It now also produces an immutable, palette-compressed `ChunkSnapshot` that retains exact global state IDs (including property variants) and exposes bounded coordinate lookups. The decoded snapshot is now installed into the receiving player's bounded `CompensatedWorld` snapshot history from the outbound packet observer. `getBlockStateIdAtTime` exposes exact protocol IDs only while the delivered baseline is still valid; block/multi-block changes and unloads invalidate it conservatively. This is an initial per-viewer baseline integration with bounded replay of exact outbound block-state updates, not complete world replication: Bukkit `BlockData` strings are not reconstructed, legacy/bulk chunk formats do not establish a baseline, indirect world-change coverage and entity replication still need expansion, and live gameplay validation remains outstanding. Unknown or unparsed packet families must not be treated as a complete client-world snapshot.
