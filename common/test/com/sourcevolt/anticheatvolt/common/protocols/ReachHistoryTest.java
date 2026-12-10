package com.sourcevolt.anticheatvolt.common.protocols;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.impl.server.WorldReplicationHistory;
import com.sourcevolt.anticheatvolt.api.movement.MovementHistory;

class ReachHistoryTest {

    @Test
    void acceptsOnlyCompleteSameWorldHistoricalPairs() {
        MovementHistory.Frame attacker = new MovementHistory.Frame(1, 100L, "world",
                0, 64, 0, 0, 0, 0, 0, 0, true, false);
        WorldReplicationHistory history = new WorldReplicationHistory(16, 1_000L);
        UUID id = UUID.randomUUID();
        history.recordEntity(5, id, "world", "PLAYER",
                3, 64, 0, 0, 0, 2.7, 64, -0.3, 3.3, 65.8, 0.3,
                false, 100L);
        WorldReplicationHistory.EntityChange target = history.entityAtOrBefore("world", 5, 100L);

        assertTrue(ReachHistoryGuard.hasHistoricalPair(attacker, target, "world"));
        assertFalse(ReachHistoryGuard.hasHistoricalPair(null, target, "world"));
        assertFalse(ReachHistoryGuard.hasHistoricalPair(attacker, null, "world"));
        assertFalse(ReachHistoryGuard.hasHistoricalPair(attacker, target, "nether"));

        history.recordEntity(5, id, "world", "PLAYER",
                3, 64, 0, 0, 0, 2.7, 64, -0.3, 3.3, 65.8, 0.3,
                true, 101L);
        assertFalse(ReachHistoryGuard.hasHistoricalPair(attacker,
                history.entityAtOrBefore("world", 5, 101L), "world"));
    }
}
