## Unreleased
- Movement tick counters now advance before native movement checks and avoid being incremented twice by the later packet observer.
- PingSpoof RTT measurement and pending-probe expiry now use monotonic time instead of wall-clock time.
- Compensated-world transition counts now prune expired overlays before reporting, with deterministic regression coverage.
- Hardened Scaffold Rise diagnostics: fixed first-solid-slot scanning, capped evidence history and counters, and made numeric proof formatting locale-independent.
- Native movement snapshots now retain each player's compensated-world wrapper so block checks include that player's pending world transitions.
- Player teardown now releases native movement reconciliation references and historical location samples along with compensated block history.
- Custom movement destination rewrites are validated for world consistency and finite coordinates before being applied.
- Custom movement checks now execute inside Paper's native pre-move event; cancellation and destination rewrites are applied before the server moves the player.
- Movement history and surrounding-block context now use the reconciled accepted player location rather than the raw attempted packet coordinates.
- Native movement reconciliation now uses a short monotonic freshness window so delayed packet inspections cannot consume stale Paper movement outcomes.
- Velocity scheduler methods now reject negative delays and zero/negative repeat intervals consistently, including asynchronous duration-based tasks.
- Packet-derived movement now reconciles with Paper's final native move outcome, respecting third-party cancellations and modified destinations before updating compensated player state.
- Chat checks now run through Paper's native async chat event, with check dispatch on the server thread and cancellation/message edits propagated back to chat.
- Custom PlayerMoveEvent cancellation and destination changes now propagate through Paper's native pre-move event; packet notifications remain observational.
- Fixed latency-compensated movement history selection: low ping now selects the newest sample and higher ping walks backward through bounded history.
- Completed native cancellation propagation for victim damage and item consumption, alongside the existing attack, block, toggle, command and interaction bridges.
- PacketPreReceiveEvent is now a non-cancellable observation event (legacy flag retained as deprecated); its listeners can no longer be skipped by a misleading cancellation flag.
- Routed block-break, player attack, sneak/sprint toggle, command-preprocess and freeze-movement cancellation through native Paper events instead of ineffective post-forward packet notifications; removed duplicate packet-side gameplay event dispatch.
- Fixed chunk lookup west/north of the world origin by using floor division for negative block coordinates.
- Fixed movement delta tracking by capturing the previous accepted location before native movement reconciliation; the post-dismount transition resets stale deltas.
- Legacy packet pre-receive cancellation no longer suppresses follow-up anticheat inspection; documentation now makes clear that gameplay cancellation must use native Paper events.
- Fixed 1.17+ Pong decoding to consume the full 32-bit ID; ping-spoof probes now use protocol-compatible IDs, bounded pending samples, expiry and repeated RTT deviations without external ICMP reachability checks.
- Velocity now supports cancellable consumer-based repeating scheduler tasks; tick-to-millisecond conversion uses overflow-safe 50 ms ticks.
- Ray builders now snapshot origin/direction/material/target inputs, reject null or non-finite targets and null filters, and expose defensive read-only target snapshots.
- Block-ray results now correctly flag the first non-transparent block instead of always reporting `hasBlockExceptSearched=false`.
- Fixed block-ray filtering: `ignoreAir(false)` now includes air as a hit, while custom transparent materials are honored and air remains ignored by default.
- Ray construction now rejects zero/non-finite directions, invalid positions and non-positive ranges, and normalizes a defensive vector copy to prevent unbounded ray loops and caller-state mutation.
- Database reconnect failures now surface as SQL errors instead of returning a stale or closed connection; connection lifecycle diagnostics use the plugin logger.
- Closed the remaining filtered-proof JDBC result set and replaced verification-save stack traces with contextual persistence errors.
- Guarded outbound block compensation against zero-ping values during initial connection, preventing invalid expiry windows from aborting packet inspection.
- Fixed compensated-world cache invalidation when temporary block rollback entries expire or are evicted; added a deterministic regression test for stale block snapshots.
- Replaced raw stack traces in active-ban, ban-history, proof and verification storage operations with contextual plugin logger errors.
- Closed JDBC result sets across active-ban, ban-history, proof and verification storage queries to prevent connection/resource exhaustion under repeated lookups.
- Standardized actionable logger diagnostics for account, ban, proof and verification migration failures instead of raw stack-trace output.
- Database migration history is now recorded after each successful script, so a later migration failure resumes from the last completed version instead of replaying already-applied schema changes.
- Database migration startup now fails visibly when packaged migration resources are missing or unreadable instead of silently continuing with an incomplete schema.
- Made database migrations synchronous on the startup path, closed migration query result sets, and stopped swallowing SQL failures so account-schema errors remain visible to startup.
- Hardened account IP lookups: select only UUIDs, close JDBC result sets correctly, avoid blocking on an immediately joined async task, and report unavailable database connections.

# Changelog

## Unreleased

### Source AnticheatVolt rebrand
- Replaced the visible plugin identity and Paper and Velocity metadata with Source AnticheatVolt.
- Moved bundled language and default configuration resources to `assets/sourceanticheatvolt` and renamed the translation bundles.
- Changed the plugin messaging channel to `sourcevolt:anticheatvolt`.
- Standardized the Paper command namespace on `/volt` and `/volt-*`; removed the old SourceAnticheatVolt command aliases.
- Standardized default permission nodes on the `volt.*` namespace.
- Changed Velocity's data directory to `plugins/SourceAnticheatVolt`.
- Registered the custom Paper-to-proxy messaging channel so the companion proxy can receive backend messages.
- Enforced Paper 1.21.11+ at startup and removed platform-specific scheduling branches outside Paper.
- Reused and cleanly removed packet listeners during shutdown and guarded malformed Forge mod-list packets.
- Updated Gradle project and artifact names and the CI ZIP package name.
- Disabled McLeaks and VPN/IP reputation checks by default because they contact third-party services.
- Removed the hardcoded developer UUID exemption, corrected McLeaks boolean response parsing, and prevented the certificate helper from disabling TLS verification.
- Preserved original attribution in `NOTICE.md`.

### Security, packet ingress and correctness hardening
- Authenticated internal Paper ↔ Velocity plugin messages with HMAC-SHA256, freshness checks, replay protection and bounded payloads.
- Hardened packet serialization and Netty inspection bounds; added a Bukkit-free ingress preflight for malformed movement, block-use, entity-use and held-slot packets.
- Bounded queued inbound and outbound per-player packet inspection callbacks to 512; excess observer work is skipped without blocking or dropping the original server packet flow.
- Corrected event listener unregistration and indexed detection dispatch while preserving inherited event handlers.
- Corrected block matching, negative/fractional block coordinate conversion, bounded bounding-box block enumeration and ray/hitbox intersection math.
- Fixed AntiKnockback activation, removed the inappropriate Netherite armor bypass for vertical knockback, accepted valid negative velocity values and bounded observation tasks.
- Corrected Timer averaging so missing samples do not bias packet rates downward; retained fractional average and median values.
- Hardened periodic packet analysis against absent held items, invalid TPS samples and missing detection state. Account statistics now skip unfinished storage futures instead of blocking the server thread.
- FastEat now records the actual consumed item supplied by the Paper consume event rather than assuming the main-hand item.
- Bounded the optional Velocity-side MySQL driver download and rejected oversized existing driver files before checksum verification.
- Paper startup now rejects unknown protocol-version sentinels instead of assuming an unrecognized future release is compatible.
- Routed off-thread entity-bound work through Paper's entity scheduler, preserving immediate execution for tasks already on the main thread and invoking retirement cleanup when an entity is unavailable.
- Added regression tests covering the security envelope, packet validation, serializer edge cases, block matching, geometry, coordinate conversion and empty-hand conditions.

### Audit notes
- Database account persistence now writes the `show_alert` column as well as reading it, preserving player alert preferences across saves; database load/save SQL failures now complete exceptionally instead of silently creating blank accounts or reporting successful saves.
- Detection algorithms remain the inherited implementation; this rebrand does not claim a physics-prediction rewrite.
- Packet capture still uses the existing Netty/NMS adapter layer. PacketEvents migration remains a separate engineering task.
- Player disconnect now marks the cached player as disconnecting before leave hooks; Velocity immediately removes the player cache after leave listeners, while Paper retains its short delayed cache removal.
- Paper's delayed quit cleanup now removes only the exact player-session instance; a fast reconnect retires stale disconnecting state before creating the new session, preventing old cleanup from deleting the reconnected player's cache.
- Player teardown now cancels its pending fight cooldown task and clears fight state so a disconnected player is not retained by a scheduled callback.
- Player teardown now waits for the asynchronous account-save future before disposing the cached account, and preserves the account cache if a reconnect has already created a new player lifecycle.
- Account loading now uses synchronized single-flight requests; obsolete asynchronous loads cannot overwrite an account updated by proxy synchronization or a newer lifecycle, and disposal invalidates pending loads.
- A live Paper/Velocity server startup and in-game behavior still require runtime verification.
