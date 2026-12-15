package com.sourcevolt.anticheatvolt.common.protocols;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.impl.server.WorldReplicationHistory;
import com.sourcevolt.anticheatvolt.api.movement.MovementHistory;

class ReachHistoryTest {

    @Test
    void acceptsOnlyCompleteFreshSameWorldHistoricalPairs() {
        MovementHistory.Frame attacker = new MovementHistory.Frame(1, 100L, "world",
                0, 64, 0, 0, 0, 0, 0, 0, true, false);
        WorldReplicationHistory history = new WorldReplicationHistory(16, 1_000L);
        UUID id = UUID.randomUUID();
        history.recordEntity(5, id, "world", "PLAYER",
                3, 64, 0, 0, 0, 2.7, 64, -0.3, 3.3, 65.8, 0.3,
                false, 100L);
        WorldReplicationHistory.EntityChange target = history.entityAtOrBefore("world", 5, 100L);

        assertTrue(ReachHistoryGuard.hasHistoricalPair(attacker, target, "world", 100L));
        assertFalse(ReachHistoryGuard.hasHistoricalPair(null, target, "world", 100L));
        assertFalse(ReachHistoryGuard.hasHistoricalPair(attacker, null, "world", 100L));
        assertFalse(ReachHistoryGuard.hasHistoricalPair(attacker, target, "nether", 100L));

        history.recordEntity(5, id, "world", "PLAYER",
                3, 64, 0, 0, 0, 2.7, 64, -0.3, 3.3, 65.8, 0.3,
                true, 101L);
        assertFalse(ReachHistoryGuard.hasHistoricalPair(attacker,
                history.entityAtOrBefore("world", 5, 101L), "world", 101L));
    }

    @Test
    void acceptsAStationaryAttackerWhenARecentHeartbeatFrameExists() {
        MovementHistory history = new MovementHistory(4);
        history.add(new MovementHistory.Frame(20, 1_000L, "world",
                0, 64, 0, 0, 0, 0, 0, 0, true, false));
        history.add(new MovementHistory.Frame(20, 1_500_000_000L, "world",
                0, 64, 0, 0, 0, 0, 0, 0, true, false));

        WorldReplicationHistory.EntityChange target = entity(5, 1_500_000_000L, false);
        assertTrue(ReachHistoryGuard.hasHistoricalPair(history.latest(),
                target, "world", 1_500_000_000L));
    }

    @Test
    void rejectsAnAttackerFrameThatIsTooOldForTheRewindWindow() {
        MovementHistory.Frame staleAttacker = new MovementHistory.Frame(1, 100L, "world",
                0, 64, 0, 0, 0, 0, 0, 0, true, false);
        WorldReplicationHistory.EntityChange recentTarget = entity(5, 2_000_000_101L, false);

        assertFalse(ReachHistoryGuard.hasHistoricalPair(staleAttacker,
                recentTarget, "world", 2_000_000_101L));
    }

    @Test
    void acceptsAStationaryTrackedTargetBaselineOlderThanTheMovementWindow() {
        MovementHistory.Frame recentAttacker = new MovementHistory.Frame(1, 2_000_000_101L, "world",
                0, 64, 0, 0, 0, 0, 0, 0, true, false);
        WorldReplicationHistory.EntityChange stationaryTarget = entity(5, 100L, false);

        assertTrue(ReachHistoryGuard.hasHistoricalPair(recentAttacker,
                stationaryTarget, "world", 2_000_000_101L));
    }

    @Test
    void rejectsSnapshotsFromAfterTheRequestedRewindTimestamp() {
        MovementHistory.Frame futureAttacker = new MovementHistory.Frame(1, 101L, "world",
                0, 64, 0, 0, 0, 0, 0, 0, true, false);
        WorldReplicationHistory.EntityChange futureTarget = entity(5, 101L, false);

        assertFalse(ReachHistoryGuard.hasHistoricalPair(futureAttacker,
                futureTarget, "world", 100L));
    }

    private static WorldReplicationHistory.EntityChange entity(int id, long timestamp, boolean removed) {
        WorldReplicationHistory history = new WorldReplicationHistory(16, 3_000_000_000L);
        history.recordEntity(id, UUID.randomUUID(), "world", "PLAYER",
                3, 64, 0, 0, 0, 2.7, 64, -0.3, 3.3, 65.8, 0.3,
                removed, timestamp);
        return history.entityAtOrBefore("world", id, timestamp);
    }
}