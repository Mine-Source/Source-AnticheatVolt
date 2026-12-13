# Offline validation without an owner-operated Minecraft server

This plan keeps validation inside GitHub Actions. CI provisions disposable Paper and Velocity processes, runs deterministic JVM tests, and destroys the processes at job exit. No home server, public IP, paid hosting, or manually connected player is required.

## Test layers and what each proves

| Target | Offline method | What it can prove | What it cannot prove |
| --- | --- | --- | --- |
| World mutation coverage | Model-based JUnit replay tests, event-family fixtures, exact BlockData/state-ID assertions, chunk unload/reload and entity-ID reuse timelines | Journal ordering, rewind answers, bounded retention, invalidation and fail-closed behavior for fixtures | That Paper emits every event in every server/plugin combination |
| Movement fidelity | Deterministic property tests plus golden traces from disposable Paper; compare predicted deltas with server-observed positions and report residual distributions by supported state | Numerical stability, deterministic replay, measured parity for sampled Paper states | Universal vanilla parity or correctness for excluded states |
| Packet fuzzing | Fuzz decoded packet wrappers and serialized protocol payloads; mutate lengths, IDs, coordinates, null entries, ordering, truncation and queue pressure | Observer robustness, bounded memory, no uncaught exception, correct invalidation after observation gaps | Every upstream network stack or future protocol version |
| Concurrency/load | JVM stress tests plus disposable Paper/Velocity with scripted clients at 1/20/50/100 connections | Bounded structures, race safety, integration and repeatable relative load measurements in CI | Production hardware capacity or exact human-player distribution |
| Legitimate/modified clients | Scripted clients connected to ephemeral Paper: ordinary movement and block interactions, then impossible movement, packet bursts, invalid ordering and latency/jitter profiles | End-to-end handling of reproducible legitimate and adversarial sequences; candidate false-positive signals for the defined corpus | Equivalence to every commercial cheat client or human play style |

## Required CI architecture

1. Pure JVM suite: Java 21 build and tests, including deterministic reference-model tests for world rewind and seeded movement-property tests. Every random test logs a fixed seed.
2. Disposable server pair: start Paper 1.21.11 and Velocity 3.4.0-SNAPSHOT from checksum-verified PaperMC downloads. Use loopback-only ports, offline-mode test identities, short timeouts and unconditional process cleanup.
3. Protocol client harness: connect scripted clients to disposable Paper. Keep separate labelled corpora: legitimate walking/sprinting/sneaking/jumps/turns/block interactions/idle; adversarial impossible position deltas/repeated position packets/malformed payloads/out-of-order samples/bursts/jitter/loss. Store scenario seed, server build, protocol version, client count, packet totals, connection outcomes and logs as CI artifacts.
4. Fuzz lane: deterministic seeded mutation of packet wrappers and protocol payloads with time/memory ceilings. Any observer exception, unbounded queue growth, or stale history returned after a coverage gap fails the job.
5. Load lane: run 1, 20, 50 and 100 scripted clients in stages. Record p50/p95/p99 tick time where available, CPU, heap/GC, allocation rate, packet queue drops, journal occupancy and duration. Compare against the same Paper server without the plugin; report deltas, not universal capacity.
6. Evidence gate: preserve JSON/CSV and logs. Calculate false-positive rate only over labelled legitimate samples and report adversarial detection separately. Synthetic results are labelled synthetic, never real-player. Keep automatic punishments disabled.

## Implementation status

- Existing build workflow runs Java 21 unit tests and packages Paper/Velocity.
- Existing runtime workflow provisions disposable Paper and Velocity servers and verifies plugin enablement.
- Added a full Paper 1.21.11 + Velocity 3.4.0-SNAPSHOT integration job with modern forwarding, shared authenticated plugin-messaging secret, scripted clients connected through the proxy, and combined Paper/Velocity CPU/RSS plus Paper TPS/MSPT evidence.
- Existing world history tests include concurrent readers/writer and bounded journal checks.
- Added seeded, model-based 5,000-transition world rewind coverage in WorldReplicationModelTest.
- Added entity removal and numeric entity-ID reuse timeline coverage in WorldReplicationEntityLifecycleTest.
- Added 20,000 seeded movement inputs with finite-state and deterministic-output assertions in MovementSimulatorPropertyTest.
- Added 10,000 seeded malformed payload samples across packet primitive readers plus 5,000 seeded malformed payloads through the registered 1.21.11 packet decoders in PacketSerializerFuzzTest.
- Added a live ingress fuzz lane: 24 logged-in disposable clients send deterministic malformed raw packet frames for selected 1.21.11 serverbound IDs after the scripted gameplay/load stage against Paper and, in the proxied lane, Velocity; compression is disabled for these probes, Paper is checked through RCON, and a separate packet-fuzz report is uploaded. Fuzzing is deliberately sequential so a failed gameplay fixture cannot shut down the server underneath a concurrent fuzz process.
- Added full ordered packet-ID assertions for all 66 serverbound and 139 clientbound Minecraft 1.21.11 play packets, cross-checked against the upstream protocol registry; corrected packet order, dedicated PlayerInput mapping, modern lpVec3 velocity and 1.21.11 entity/explosion/multi-block payload readers.
- Stabilized the legitimate client corpus on a deterministic flat pad and explicitly emits 1.21.11 player-input flags during scripted movement.
- Added Paper redstone power BlockData transition capture, including numeric redstone-wire levels and binary powered states.
- The direct-Paper and Paper-through-Velocity jobs run real scripted player block-break and block-place actions plus player bucket empty/fill, piston base/head extend/retract, redstone-power, fluid-flow, sponge absorption, falling-block conversion, explosion and non-player entity spawn/teleport/removal fixtures, a labelled legitimate movement sequence and an adversarial position-packet sequence against disposable Paper with shadow-only movement sampling enabled. A separate plugin-disabled Paper job runs the same synthetic 1/20/50/100 client load stages by default on the same dynamically prepared spawn pad. An additional comparison job joins matching client-count stages and reports TPS/MSPT and interval CPU/RSS deltas; run-to-run variance remains a limitation. It exports per-client movement residual CSVs and currently calculates sample count, mean and p95 residual per client trace; broader state-stratified residual reporting remains pending. It captures each client's violation-ledger output for candidate false-positive review, runs configurable 1/20/50/100-client stages, defaulting to all four, captures TPS/MSPT through loopback RCON and samples JVM process CPU/RSS, then uploads JSON/CSV evidence and server logs.
- Still to implement: broader Netty observer-pipeline fuzzing across more packet IDs/states, verification that each Paper world mutation is present in the per-viewer rewind journal (not only that the world changed), broader movement-vs-server residual traces across vehicles, effects and dimensions, state-stratified residual reporting, heap/GC/allocation and packet-queue metrics, plus more rigorous repeated-run performance confidence intervals. CI is not yet full false-positive calibration or a production capacity benchmark. The plugin-disabled Paper control is now implemented as a separate job with the same flat spawn pad, matching synthetic client stages and concurrent raw packet-fuzz burst, plus TPS/MSPT and CPU/RSS artifacts.

## Safety and interpretation

Movement enforcement and automatic punishments remain disabled during synthetic runs. Adversarial clients are test fixtures, not a basis for bans. Do not tune enforcement thresholds from synthetic data alone. A check can be promoted only after its supported-state coverage and labelled false-positive review are complete.