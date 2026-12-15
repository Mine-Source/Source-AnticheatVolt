package com.sourcevolt.anticheatvolt.common.protocols;

import com.sourcevolt.anticheatvolt.api.impl.server.WorldReplicationHistory;
import com.sourcevolt.anticheatvolt.api.movement.MovementHistory;

/** Conservative validation for time-aligned Reach geometry inputs. */
final class ReachHistoryGuard {
    static final long MAX_SAMPLE_AGE_NANOS = 2_000_000_000L;

    private ReachHistoryGuard() {}

    static boolean hasHistoricalPair(MovementHistory.Frame movement,
            WorldReplicationHistory.EntityChange target, String world, long rewindTimestampNanos) {
        return movement != null && target != null && !target.removed
                && world != null && world.equals(movement.world) && world.equals(target.world)
                && isFreshAt(movement.timestampNanos, rewindTimestampNanos)
                // Entity replication keeps a last-known baseline for tracked,
                // stationary entities. Its age alone does not make that state
                // invalid; intervening movement snapshots are selected by the
                // journal, while future snapshots are never accepted.
                && target.timestampNanos <= rewindTimestampNanos;
    }

    private static boolean isFreshAt(long sampleTimestampNanos, long rewindTimestampNanos) {
        long age = rewindTimestampNanos - sampleTimestampNanos;
        return age >= 0L && age <= MAX_SAMPLE_AGE_NANOS;
    }
}