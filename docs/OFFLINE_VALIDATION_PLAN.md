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
- Existing world history tests include concurrent readers/writer and bounded journal checks.
- Added seeded, model-based 5,000-transition world rewind coverage in WorldReplicationModelTest.
- Added 20,000 seeded movement inputs with finite-state and deterministic-output assertions in MovementSimulatorPropertyTest.
- Still to implement: disposable-server client driver, packet fuzz corpus/runner, event-family mutation fixture expansion, and automated MSPT/CPU/heap artifact collection. Until those lanes exist, CI must not be described as having completed end-to-end player, cheat-client, or Paper/Velocity performance testing.

## Safety and interpretation

Movement enforcement and automatic punishments remain disabled during synthetic runs. Adversarial clients are test fixtures, not a basis for bans. Do not tune enforcement thresholds from synthetic data alone. A check can be promoted only after its supported-state coverage and labelled false-positive review are complete.