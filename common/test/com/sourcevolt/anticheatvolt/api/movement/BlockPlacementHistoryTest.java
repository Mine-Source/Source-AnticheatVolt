package com.sourcevolt.anticheatvolt.api.movement;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BlockPlacementHistoryTest {

    private BlockPlacementHistory.Frame frame(long time, String world, int blockX) {
        return new BlockPlacementHistory.Frame(time, world, "STONE", blockX, 64, 0,
                blockX + 0.5D, 65.0D, 0.5D, 0.0F, 80.0F, false);
    }

    @Test
    void keepsBoundedChronologicalPlacementFrames() {
        BlockPlacementHistory history = new BlockPlacementHistory(4);
        for (int i = 0; i < 6; i++) assertTrue(history.add(frame(i, "world", i)));
        assertEquals(4, history.size());
        assertEquals(2, history.snapshot().get(0).blockX);
        assertFalse(history.add(frame(5, "world", 99)));
    }

    @Test
    void clearsOnWorldChange() {
        BlockPlacementHistory history = new BlockPlacementHistory();
        history.add(frame(-20, "world-a", 0));
        history.add(frame(-10, "world-b", 1));
        assertEquals(1, history.size());
        assertEquals("world-b", history.latest().world);
    }

    @Test
    void rejectsInvalidFramesAndCapacity() {
        assertThrows(IllegalArgumentException.class, () -> new BlockPlacementHistory(2));
        assertThrows(IllegalArgumentException.class, () ->
                new BlockPlacementHistory.Frame(1, "world", "STONE", 0, 64, 0,
                        Double.NaN, 65, 0, 0, 0, false));
    }
}
