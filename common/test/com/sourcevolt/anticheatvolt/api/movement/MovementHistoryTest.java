package com.sourcevolt.anticheatvolt.api.movement;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MovementHistoryTest {

    private MovementHistory.Frame frame(long tick, long timestamp, double x) {
        return new MovementHistory.Frame(tick, timestamp, "world", x, 64, 0,
                0, 0, 0, 0, 0, true, false);
    }

    @Test
    void preservesInsertionOrderWhenTimestampsAreEqual() {
        MovementHistory history = new MovementHistory(4);
        MovementHistory.Frame first = frame(10, 1_000L, 1.0D);
        MovementHistory.Frame second = frame(10, 1_000L, 2.0D);

        history.add(first);
        history.add(second);

        assertEquals(2, history.size());
        assertSame(second, history.latest());
        assertSame(second, history.atOrBefore(1_000L));
        assertEquals(first, history.snapshot().get(0));
        assertEquals(second, history.snapshot().get(1));
    }

    @Test
    void acceptsFreshHeartbeatFramesWithoutAdvancingTheMovementTick() {
        MovementHistory history = new MovementHistory(4);
        history.add(frame(10, 1_000L, 1.0D));
        history.add(frame(10, 500_001_000L, 1.0D));

        assertEquals(2, history.size());
        assertEquals(10L, history.latest().tick);
        assertEquals(500_001_000L, history.latest().timestampNanos);
        assertSame(history.latest(), history.atOrBefore(500_001_000L));
    }

    @Test
    void rejectsFramesThatMoveBackwardsInTimeOrTick() {
        MovementHistory history = new MovementHistory();
        history.add(frame(10, 1_000L, 1.0D));
        history.add(frame(9, 1_001L, 2.0D));
        history.add(frame(11, 999L, 3.0D));

        assertEquals(1, history.size());
        assertEquals(1.0D, history.latest().x);
    }

    @Test
    void clearsOldWorldFramesWhenWorldChanges() {
        MovementHistory history = new MovementHistory();
        history.add(frame(10, 1_000L, 1.0D));
        history.add(new MovementHistory.Frame(11, 1_001L, "nether", 2, 64, 0,
                0, 0, 0, 0, 0, true, false));

        assertEquals(1, history.size());
        assertEquals("nether", history.latest().world);
    }
}