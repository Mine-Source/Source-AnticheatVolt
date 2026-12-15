# Runtime validation matrix

Automated CI is split into two layers. For local/server trace collection, `movement.prediction.shadow.enabled: true` enables Paper input/environment sampling and stores bounded residual metrics only; it does not affect enforcement and defaults to false. Sampling is restricted to survival/adventure ground/air movement represented by the current model. Flying, gliding, riptiding, vehicles, swimming, water/lava, powdered snow/frozen states, climbing, levitation and slow-falling frames are excluded rather than compared against an incomplete model. Admins can inspect sample count, mean residual and p95 residual using `/volt debug <player> movement` or `/volt debug movement` for themselves. Export the bounded raw sample window with `/volt debug <player> movement export` (or `/volt debug movement export` for themselves); CSV files are written under `plugins/Source AnticheatVolt/movement-traces/`. These aggregates and exports are diagnostic only: the shadow sampler excludes unsupported states and is not a substitute for labelled vanilla/client trace sessions when calibrating a check.



- `Build Source AnticheatVolt`: Java 21 compilation, common and Paper-module unit tests, packaging, and unsupported-platform checks.
- `Paper + Velocity runtime smoke`: downloads Paper 1.21.11 and Velocity 3.4.0-SNAPSHOT through PaperMC Fill v3, verifies SHA-256 checksums, starts clean servers with the built plugins, and asserts that Source AnticheatVolt enables on both platforms. The Paper job also verifies that detection handlers register without invalid-parameter warnings and that staged punishments and shadow prediction remain disabled.

The smoke workflow validates startup and plugin loading only. It does not claim gameplay correctness or false-positive safety.

## Required live Paper + Velocity checks

Run these with automatic kick, auto-ban and setback disabled (`punishments.staged.enabled: false`).

| Area | Scenarios | Expected result |
| --- | --- | --- |
| Collision shapes | Full blocks, slabs, stairs, fences, walls, trapdoors, open doors, scaffolding, honey/slime, waterlogged blocks, half-block step-up and low ceilings | Resolver uses Paper's native collision query for block shapes, collidable entities and world border; bounded 0.6-block step-up only when grounded and horizontal progress improves; no synchronous chunk loads |
| Chunk boundaries | Walk/jump across loaded and unloaded chunk edges; repeat with high ping | No chunk generation/load from prediction; unavailable collision data is treated as unavailable, not as cheating |
| World replication | Place/break/multi-place, explosions, pistons, fluid flow and level changes, burn/fade/form/grow/spread, bonemeal fertilization, farmland moisture and cauldron changes, Paper block-destroy events, entity-driven block changes, leaf decay, sponge absorption, entity spawn/move/pose/track/untrack/teleport/death and velocity changes | Observed block transitions retain full before/after BlockData and are recorded only for same-world viewers who have received the chunk; entity observers retain timestamped hitbox snapshots for tracked viewers; supported modern chunk packets establish bounded per-viewer global-state-ID baselines and exact outbound block updates are replayed; legacy/bulk formats and incomplete, evicted or ambiguous coverage remain unknown; histories expire and clear on lifecycle transitions |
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

The packet observer records per-viewer `UNLOAD_CHUNK` events using server monotonic timestamps. Historical block queries remain valid before an unload and become unknown after it. A later chunk-send boundary is only a lifecycle marker, not a snapshot, and never clears an evicted coordinate, truncated chunk, or global coverage gap. A block becomes queryable again only when an observed transition for that exact coordinate supplies a trustworthy after-state beyond the gap. Queries that would bridge a gap, including queries that try to use a later transition's before-state, return unknown. Capacity overflow and explicit coverage gaps fail closed. Modern decoded chunk payloads are separately retained in a bounded per-viewer snapshot cache (up to 512 chunks / 8 MiB, with at most 1,024 exact block-state updates per chunk). The byte budget may evict snapshots before the chunk-count cap is reached; evicted or ambiguous coverage remains unknown rather than falling back to stale state. A snapshot is recorded only from the outbound chunk packet for its recipient. Exact single-block and multi-block protocol state IDs are replayed over that baseline using monotonic timestamps captured at outbound packet entry (up to 256 updates per chunk); entity-scheduler processing delay does not shift the observed client-send time. Legacy explosion packets also replay their bounded affected-block list as air; the 1.21.8+ explosion format has no affected-block list and relies on ordinary block updates. Unknown IDs, missing update data, out-of-order delivery, update overflow and unloads invalidate the chunk from the ambiguous timestamp; queries before that boundary remain available, while queries at/after it return unknown until a fresh full snapshot arrives. Oversized, dropped, or failed outbound packet inspections invalidate all viewer chunk baselines and the block journal on the entity scheduler. Unknown outbound packet IDs are ignored because unrelated packets do not necessarily mutate block state; all known block/chunk mutation packet families are handled explicitly. The Speed `same-diff` heuristic now requires five consecutive matching airborne vertical deltas, resets on ground/liquid/climb/vehicle/world changes, and tolerates small floating-point noise; it remains uncalibrated against real player traces. Fly `suspicious-y` no longer parses `Double.toString()` for scientific notation or exempts one magic coordinate; it requires five consecutive finite, non-zero airborne deltas below `1e-4`, with liquid/scaffold/climb/vehicle/world and Bedrock-footing exclusions. It also remains uncalibrated against live traces. AimBot GCD now uses fixed-point milli-degree deltas and a proper Euclidean GCD, and its low-yaw exemption uses absolute yaw; only actual `ATTACK` actions start the combat window, which expires after 250 ms (five ticks) using a monotonic timestamp without scheduling per-attack tasks, and samples/streaks reset across combat gaps. This repairs precision/state errors but still needs real trace calibration. `CheckManager` now accepts concrete `CheckData` subclasses, restoring annotated handlers that were previously rejected at startup; the Paper smoke workflow asserts that no `Invalid parameters in check` warnings occur. Outbound inspection now has both a per-connection task-count cap and a 1 MiB copied-buffer budget; inbound inspection also has a per-connection task-count cap and a 1 MiB pending-packet budget. Inbound oversized, unknown, malformed-to-the-observer, preflight-rejected, queue-dropped, or unschedulable packets mark an observation gap; the first subsequent decoded packet is skipped for detection with a short invincibility window so timing/count checks do not treat missing observations as player behavior. Eviction, world change and disconnect release retained snapshot storage. Modern protocol IDs are reconstructed into Bukkit-compatible `BlockData` strings for exact 1.13, 1.14, 1.14.4, 1.15, 1.16, 1.17, 1.18, 1.19, 1.19.2, 1.19.3, 1.19.4, 1.20, 1.20.2, 1.20.4, 1.20.6, 1.21.3, 1.21.4, 1.21.5, 1.21.6, 1.21.8 and 1.21.11 registries. For versions without a matching exact registry, `CompensatedWorld.getBlockDataAtTime` fails closed whenever a modern per-viewer snapshot or coverage gap applies; it will not substitute server-side mutation history for a viewer-specific state that has not been reconstructed.

The isolated 1.18+ chunk-section decoder now derives section count from the receiving player's actual dimension height, handles negative minimum build heights, validates the bounded section payload, and resolves local palette indices to global block-state IDs. It now also produces an immutable, palette-compressed `ChunkSnapshot` that retains exact global state IDs (including property variants) and exposes bounded coordinate lookups. The decoded snapshot is now installed into the receiving player's bounded `CompensatedWorld` snapshot history from the outbound packet observer. Historical material lookups prefer packet-timestamped per-viewer state IDs and reject unknown registry IDs; modern single- and multi-block decoders preserve unresolved state IDs as unknown rather than silently converting them to air; AirPlace now skips checks when any target/neighbor block lacks authoritative historical coverage instead of substituting live world state. `getBlockStateIdAtTime` exposes exact protocol IDs only while the delivered baseline is still valid; exact single/multi-block updates are replayed in packet order, while unknown states, missing update data, unloads, out-of-order delivery, replay overflow, inspection gaps and cache eviction fail closed. This is an initial per-viewer baseline integration with bounded replay of exact outbound block-state updates, not complete world replication: complete Bukkit `BlockData` reconstruction is available for exact 1.13, 1.14, 1.15, 1.16, 1.17, 1.18, 1.19, 1.19.2, 1.19.3, 1.19.4, 1.20, 1.20.2, 1.20.4, 1.20.6, 1.21.3, 1.21.4, 1.21.5, 1.21.6, 1.21.8 and 1.21.11 registries, while other protocol registries may still lack an exact state table; legacy/bulk chunk formats do not establish a baseline, indirect world-mutation coverage and entity-replication edge cases still need expansion and live validation, and live gameplay validation remains outstanding. Unknown or unparsed packet families must not be treated as a complete client-world snapshot. The bounded replication journal now also marks out-of-order block, chunk-lifecycle and entity observations as unusable for the affected identity (or globally if its bounded ambiguity index overflows), rather than silently returning the last stale pose/state. The per-viewer chunk snapshot cache also retains bounded per-chunk and global invalidation watermarks when no baseline exists, when an update arrives before its delayed baseline, or when inspection coverage is lost; snapshots captured at or before those boundaries cannot restore stale coverage. Modern chunk decoding rejects local palettes with invalid lengths and packed arrays whose long count is not exact, rather than constructing a partial snapshot from default indices.


Temporary per-player block compensation overlays accept durations in milliseconds but use `System.nanoTime()` deadlines internally, so wall-clock corrections cannot extend or prematurely expire a rollback window. The public legacy `BlockTransition` constructor retains its existing wall-clock semantics; the compensated-world implementation uses the explicit monotonic factory.


The Paper player adapter returns `null` when Bukkit cannot expose a remote socket address (for example, before address resolution or on an address-less proxied connection). It must not synthesize `127.0.0.1`, because that value is a real loopback address and would conflate unrelated players in IP-based checks. Callers must treat an unavailable address as unknown.


For 1.18+ worlds, the Paper adapter obtains the minimum build height from the actual world instance instead of assuming every dimension starts at Y=-64. This matters for Nether, End and custom dimensions; legacy versions retain their historical zero minimum.


The local CIDR parser treats IPv4-mapped IPv6 hexadecimal prefixes case-insensitively, as required for IPv6 literals. An uppercase `::FFFF:` prefix must not be rejected solely because of letter casing.


The PingSpoof processor only decodes a response after confirming the concrete packet wrapper is `NPacketPlayInPong`. A packet enum/type label without the expected decoded payload is ignored rather than blindly cast, so malformed or mismatched wrappers cannot abort packet processing.


The reflective check dispatcher now protects argument preparation as well as method invocation. If a `CheckData` factory or handler throws, the failure is logged with the check/event/player context instead of escaping before the dispatcher’s exception boundary.


When a Paper connection has no resolved remote socket address, account loading now preserves the previously stored IP instead of overwriting it with `null`. The runtime adapter still reports the address as unknown; the persistence layer does not fabricate or erase a last-known value.

A decoded chunk-send event whose snapshot has an invalid or over-budget storage estimate invalidates that chunk's prior per-viewer baseline at the event timestamp. An unusable replacement must not leave an older snapshot available to rewind queries as if the client still had complete coverage.

Paper movement capture now rejects non-finite position or rotation values before they enter the custom movement event/state pipeline. The monitor-stage capture also drops and clears its one-shot native outcome if a later plugin supplies an invalid or cross-world destination, preventing malformed telemetry from throwing during history-frame construction or contaminating subsequent packet reconciliation.

Packet handlers that decode movement, block-place, entity-action, held-slot or entity-velocity payloads now verify the concrete decoded wrapper in addition to the packet type before casting. A mismatched or malformed wrapper is ignored by that check rather than causing a `ClassCastException` in the packet event dispatch path.

Entity-use and entity-action enum checks use null-safe identity comparisons. A decoded packet with a missing action value is ignored by those checks instead of throwing a `NullPointerException` while processing the packet.

The packet-wrapper audit also covers the remaining movement and combat handlers: motion, sprint/entity-action and entity-use checks now require their concrete decoded packet class before casting. Nullable entity-use, sprint-action and block-dig enum values are compared safely, so malformed decoded payloads are skipped instead of throwing during combat checks.

The check dispatcher now isolates runtime failures in activation and condition evaluation per check as well as failures during argument construction and reflective invocation. A faulty condition or platform adapter is logged with check/event/player context and does not abort the remaining checks for that event.

The central inbound packet-state observer applies the same concrete-wrapper check to flying packets before decoding position/look flags. A type-label/payload mismatch therefore cannot throw before individual detection handlers get the chance to skip the malformed sample.

Adapters for 1.14.4, 1.19.2, 1.19.4, 1.20, 1.20.2, 1.20.4, 1.21.3, 1.21.4, 1.21.5, 1.21.6 and 1.21.8 now load matching versioned block registries; the existing exact 1.13–1.19, 1.20.6 and 1.21.11 tables remain version-scoped. Exact global block-state IDs from per-viewer chunk snapshots can be decoded back into namespaced block-data strings, including enum, integer and boolean properties. IDs outside the active registry or property definitions that cannot be decoded remain unknown; the implementation does not guess a material or property value. This closes the modern-snapshot BlockData reconstruction gap for every bundled version with an exact registry.

Each loaded block-state table records its source Minecraft version. Historical material and BlockData lookups compare that registry version with the running server version before decoding. Shared adapters or protocol versions that currently reuse another release's packet class but do not have a matching block registry fail closed instead of interpreting a state ID against a neighboring release's table.

`NamedVersion.getPacketId` now searches the packet maps that actually contain the requested packet type. The previous membership condition skipped the matching map and could return `-1` for every registered packet type, breaking packet-ID lookup for outbound/serialization integrations.

Version-name resolution now selects the longest matching supported version token. This prevents a broad prefix such as `1.21` or `1.20` from shadowing more specific releases such as `1.21.11` or `1.20.6`; null/blank names resolve to the unknown-version sentinel.

`JsonMaterial.isSolid()` now uses the registry's collision-shape classification instead of the `diggable` flag. Diggability describes mining behavior (for example, water is diggable and bedrock is not), so it is not a valid proxy for whether a block has a collision shape.

Version-name matching also requires a token boundary after the candidate version (end of string, release suffix, build suffix or whitespace), avoiding false prefix matches such as interpreting `1.21.110` as `1.21.11`.

The versioned block-state tables are sourced from the `PrismarineJS/minecraft-data` PC data set (`data/pc/<version>/blocks.json`); each adapter loads only its explicitly selected version directory.

Violation-ledger check identifiers retain a strict 96-character limit. Composite detection keys that exceed it are shortened with a stable UUID-derived suffix, preserving bounded storage without collapsing distinct long check names into the same prefix.

Netty preflight validation also rejects inbound entity-action payloads with a negative entity ID or missing action, and block-dig payloads with a missing action, position or face. These malformed decoded values are rejected before reaching the server's gameplay decoder; unknown packet families remain pass-through.

Entity replication now validates target/current poses, computed hitboxes and velocity before recording. If a tracked entity snapshot is malformed or cannot be constructed, only that entity's rewind history is invalidated for affected viewers; the event callback does not propagate an invalid snapshot exception or reuse a stale hitbox.

Player pose-change samples apply the same finite-coordinate, finite-rotation and bounded-eye-height checks before entering movement history. Invalid third-party pose mutations are omitted rather than throwing from a Paper event callback.


## Offline validation without a user-owned server

The CI-only approach and its evidence limits are documented in [OFFLINE_VALIDATION_PLAN.md](OFFLINE_VALIDATION_PLAN.md). Offline tests include a seeded 5,000-transition world rewind model, entity removal/ID reuse, 20,000 seeded movement inputs and 10,000 malformed payload samples, including lpVec3. The 1.21.11 packet-ID tables are asserted in full against the official protocol order (66 serverbound and 139 clientbound entries); the parser covers PlayerInput, modern velocity, entity sync/teleport, explosion and multi-block changes. The disposable Paper job runs scripted break/place, piston extend/retract, redstone, fluid, sponge, falling-block and explosion mutations; legitimate movement on a deterministic flat spawn pad with explicit player-input flags; adversarial position packets; and configurable 1/20/50/100-client stages. It also runs 24 raw malformed packet-frame clients concurrently with the 20-client movement-load stage against live Paper and, in the proxied integration lane, Velocity ingress with compression disabled; each pass verifies backend RCON health and uploads a separate fuzz report. A separate plugin-disabled Paper control job runs the same flat spawn pad, matching synthetic load stages and concurrent raw packet-fuzz burst. A further integration job routes the scripted clients through Velocity into Paper with modern forwarding and a shared authenticated plugin-messaging secret, collecting both processes' CPU/RSS plus Paper TPS/MSPT. The jobs upload JSON/CSV evidence and logs. This is synthetic end-to-end coverage, not commercial cheat-client equivalence, complete observer fuzzing, calibrated false-positive rates, or a production performance benchmark.

## Synthetic runtime evidence — 2026-12-14

Latest verified branch head before this documentation update: `080bec4bb847b1d966b03e0bb6c289ccdfa5fc25`.

- Java 21 build and automated tests passed: Actions run [49218139800](https://github.com/Mine-Source/Source-AnticheatVolt/actions/runs/49218139800).
- Paper 1.21.11 + Velocity 3.4.0-SNAPSHOT runtime workflow passed: Actions run [49218143257](https://github.com/Mine-Source/Source-AnticheatVolt/actions/runs/49218143257). All five jobs passed: Paper runtime, Paper control, Paper-through-Velocity integration, Velocity runtime, and performance comparison.
- The disposable Paper harness completed with no scenario failures. Its client-driven cases confirmed block break/place, bucket empty/fill, cauldron fill, door/trapdoor interaction, bonemeal growth, piston extension, sticky-piston retraction (including `extended=false` and pulled payload), player-placed sponge, sponge absorption/wet conversion, falling-block landing, redstone power, fluid flow and explosion changes. Per-viewer snapshots and journal after-states matched for all 21 queried world transitions.
- The legitimate movement client exported 85 shadow samples (mean residual 0.114, p95 0.196); the adversarial client retained 38 evidence entries. One- and 20-client load stages spawned all requested clients; all 20 synthetic legitimate load clients had zero retained violation evidence. This is a narrow synthetic corpus, not a measured false-positive rate for real players.
- The 24-client malformed-frame run reported no harness failures and the Paper health query remained responsive (reported one-minute TPS 19.5). This exercises raw malformed frame ingress, not every decoded observer wrapper or every protocol/version combination.
- The same-runner-class CI comparison at 20 clients measured 9.4 ms average MSPT with the plugin versus 2.6 ms in the plugin-disabled control (+6.8 ms); mean process CPU was 74.25% versus 20.52%, and mean RSS was approximately 2.59 GiB versus 1.84 GiB. These are CI-relative samples from separate GitHub-hosted runner instances, not a controlled same-host benchmark or production capacity estimate. The overhead remains a priority for profiling and optimization; do not describe this result as performance parity.

These results close the previously failing synthetic sponge-placement and sticky-piston-retraction fixtures on this exact run. They do not close live-player calibration, latency/jitter/loss coverage, broader client diversity, full vanilla movement parity, or production load acceptance. Keep shadow enforcement and all automatic punishments disabled.

## Hot-path optimization notes — 2026-12-14

The check dispatcher now allocates its shared tri-state condition cache only when an event reaches a predicate marked for caching. Events whose applicable checks use no cached predicates avoid that per-event byte-array allocation. CPU timing also avoids the per-check `System.nanoTime()` reads when the CPU monitor is disabled. These changes preserve the existing condition-result sharing and monitoring behavior; they are code-path allocation reductions, not yet a measured server-performance improvement.

The reflective handler invocation still builds its argument array. Do not replace it with a `MethodHandle` or another invocation strategy without a controlled benchmark and tests for every supported handler signature and exception path. The processor collection is exposed as a mutable `ArrayList`; direct iteration relies on the current lifecycle convention that processors are registered during player construction and not mutated while packet callbacks run. Any future dynamic registration API must revisit that concurrency assumption.

The latest Java 21 build/test workflow for commit `c8c67a9e09ec8b7b13e55c1e3b5bcb31a2bf733a` passed (Actions run [49252934992](https://github.com/Mine-Source/Source-AnticheatVolt/actions/runs/49252934992)). Paper runtime/control and Paper-through-Velocity integration were still running when this note was written; do not treat them as passed until their jobs finish.

## Synthetic runtime evidence — 2026-12-14 (Actions run 49260569022)

- Exact tested head: `dc649d88114e4f75e47140e74c3264e9a5e2bfde`. Java 21 build/tests passed (run 49260568754). The Paper 1.21.11 + Velocity 3.4.0-SNAPSHOT runtime workflow passed all five jobs: Paper runtime, Paper control, Paper-through-Velocity integration, Velocity runtime and performance comparison (run 49260569022).
- The disposable integration harness completed with zero reported scenario failures. All 21 per-viewer block-history assertions matched both the viewer snapshot and the journal after-state. The entity journal correctly represented an armor stand's spawn, teleport and removal lifecycle.
- The labelled legitimate movement fixture exported 86 shadow samples (mean residual 0.114, p95 0.196); the adversarial fixture used 40 position packets with 0.6-block horizontal increments and retained 39 violation entries. The legitimate fixture retained zero violations. All 20 synthetic legitimate load clients also retained zero violations. This is a small, deliberately scripted corpus, not a human-player false-positive rate or proof of cheat-client coverage.
- The 1- and 20-client stages spawned all requested clients. The 24-client malformed-frame lane sent all 24 probes, reported no harness failures or login failures, and the Paper health query remained responsive (one-minute TPS approximately 19.6). This validates only the selected raw-frame cases and ingress path; it is not exhaustive decoded-observer fuzzing.
- Performance comparison at 20 clients: plugin-enabled Paper reported 12.9 ms average MSPT versus 4.2 ms for the plugin-disabled control (+8.7 ms); mean process CPU was 65.77% versus 27.51% (+38.26 percentage points), and mean RSS was approximately 2.40 GiB versus 1.64 GiB (+778 MiB). TPS was 20.0 in both samples. The 1-client sample moved in the opposite direction (1.8 vs 5.5 ms MSPT), demonstrating substantial short-run noise. These jobs used the same GitHub-hosted runner class, not the same physical host; treat the figures as a CI signal, not a controlled benchmark or capacity estimate.
- Performance is therefore still a release blocker for acceptance: profile hot paths and repeat matched runs before claiming acceptable overhead. Add allocation/GC and queue/journal metrics before making optimization claims. Keep movement shadow mode and all automatic punishments disabled.

This run closes the previously pending startup/integration checks for the exact tested head. It does not close real-player calibration, RTT/jitter/loss coverage, broader client diversity, full vanilla movement parity, or production load acceptance.


## Rewind journal lookup indexing — 2026-12-14

- Indexed retained block transitions by world-coordinate, chunk unload/boundary markers by world-chunk, and entity transitions by entity ID.
- Historical block material/BlockData, chunk-boundary/unload, and entity lookups now inspect only the matching index rather than scanning the entire per-player journal. The index is bounded by the same journal capacity and is updated on append, eviction, retention pruning, and world reset.
- Added a regression fixture with 1,500 unrelated block transitions around a target block and verified historical material/BlockData plus unload-boundary behavior.
- This is a structural hot-path optimization. It has not yet been demonstrated as an MSPT reduction in a controlled Paper benchmark. The previous CI comparison showed substantial run-to-run noise and overhead; repeat matched runs and profile before making performance claims.


### Shadow movement telemetry CI assertion — 2026-12-14

The Paper movement predictor currently records calibration residuals only; it does not create violation levels, evidence-ledger entries, alerts, or punishments. The scripted modified-client lane therefore must not require retained VL evidence. It now checks that both labelled traces contain enough samples and that the modified client's 95th-percentile residual exceeds the legitimate baseline by at least 0.15 blocks per sampled tick. This is a telemetry-separation regression check, **not** proof that a cheat detector identifies or stops the modified client. The violation review remains informational, and legitimate-client retained evidence remains a hard false-positive gate.


## Movement model hardening — point 2

The Paper shadow adapter reconstructs vanilla keyboard input friction (0.98) after digital diagonal normalization, reads the live Paper attributes for movement speed, sneaking speed, gravity, jump strength and step height, and avoids applying a second sprint multiplier because the effective movement-speed attribute already contains the server sprint modifier. Step height is passed into the collision resolver rather than hard-coded. Ground support is determined with a bounded Paper collision probe, not the client-reported on-ground bit; the probe refuses unloaded chunks and never loads them. Frames while an item is actively being used are excluded because item-component use-speed multipliers are not yet reconstructed by the adapter.

These changes improve calibration fidelity but do **not** make the simulator vanilla-equivalent. Jump input timing/cooldown, item-use component multipliers, all client input transforms, knockback/piston impulses, every special block and plugin-modified movement still require explicit modelling or exclusion. Shadow samples remain diagnostic only and must not trigger detections or sanctions.


The vertical integrator now follows the living-entity tick order: collision/movement uses the incoming vertical velocity (or the jump impulse on the jump tick), then gravity is applied, then vertical drag. Regression tests assert the first airborne displacement, gravity/drag update, and jump-boost velocity separately. Fluid and climbing remain separate branches and are excluded by the Paper shadow sampler until their full input models are implemented.


The digital movement regression suite also checks steady-state vanilla 1.21.11 speed benchmarks on ordinary ground: walk 4.317 blocks/s, diagonal walk 4.405 blocks/s, sprint 5.612 blocks/s and sneak 1.295 blocks/s. An isolated Paper movement-calibration CI job runs the labelled client trace independently of world-replication tests, so a failure in the separate world journal fixture cannot suppress point-2 movement evidence. The harness includes walk, sprint, jump, diagonal, sneak, Speed, Slowness and Jump Boost samples plus an above-vanilla synthetic movement trace; all remain shadow-only.


The Paper shadow adapter now reconstructs client-controlled horizontal momentum from the previous observed movement delta and the corresponding post-movement drag, because Bukkit's entity velocity is not a reliable representation of normal client-driven walking. It resets this chain on world changes, missed sample ticks and large teleports. The adapter also follows Minecraft's left-positive strafe vector convention; a Paper trace exposed the prior right/left sign inversion. These changes are specifically intended to lower legitimate residuals, not to tune sanctions.


The Paper adapter now skips movement samples whose player bounding box intersects unsupported movement blocks (webs, berry bushes, honey/slime, soul blocks, powder snow, scaffolding and climbable blocks), using bounded block reads and refusing unloaded chunks. Server-originated velocity changes are captured through Paper's velocity event and supplied as a one-sample velocity override, so knockback and plugin impulses are not mistaken for ordinary player acceleration.


### Latest isolated movement calibration evidence (Paper 1.21.11)

The CI lane completed with 154 legitimate synthetic movement samples and 41 adversarial synthetic movement samples. Legitimate residual mean was 0.00825 blocks/tick and p95 was 0.02293; adversarial residual p95 was 0.68631, a 0.66338 separation. The legitimate session retained zero violation evidence; the modified trace generated 32 Fly evidence entries. Automatic punishments remained disabled. This validates the tested synthetic movement envelope only; it is not a real-client or human false-positive study.


## Network NBT protocol correction

Minecraft Java protocol 764 (1.20.2) removed the root compound name from network NBT while leaving on-disk NBT unchanged. The packet serializer now chooses the correct framing from the recipient protocol version and preserves the next packet field boundary. This fixes block-entity chunk packet decoding on modern clients; regression tests cover named legacy NBT, unnamed network NBT and null NBT with a trailing sentinel byte.
