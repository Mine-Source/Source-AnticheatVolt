package com.sourcevolt.anticheatvolt.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class VoltPlayerHistoryTest {

    @Test
    void estimatesOneWayLatencyFromRoundTripPing() {
        assertEquals(0, VoltPlayer.estimateOneWayLatencyMillis(0));
        assertEquals(25, VoltPlayer.estimateOneWayLatencyMillis(50));
        assertEquals(51, VoltPlayer.estimateOneWayLatencyMillis(101));
        assertEquals(1_000, VoltPlayer.estimateOneWayLatencyMillis(2_500));
        assertEquals(0, VoltPlayer.estimateOneWayLatencyMillis(-50));
    }

    @Test
    void historicalRewindNeverCrossesWorldBoundaries() {
        assertEquals(true, VoltPlayer.isSameWorld("world", "world"));
        assertEquals(false, VoltPlayer.isSameWorld("world", "world_nether"));
        assertEquals(false, VoltPlayer.isSameWorld("world", null));
        assertEquals(false, VoltPlayer.isSameWorld(null, "world"));
    }

    @Test
    void zeroPingUsesNewestMovementSample() {
        assertEquals(9, VoltPlayer.getPingedHistoryIndex(10, 0));
    }

    @Test
    void eachFiftyMillisecondsMovesOneSampleBack() {
        assertEquals(8, VoltPlayer.getPingedHistoryIndex(10, 50));
        assertEquals(7, VoltPlayer.getPingedHistoryIndex(10, 100));
        assertEquals(5, VoltPlayer.getPingedHistoryIndex(10, 200));
    }

    @Test
    void largeOrNegativePingStaysWithinAvailableHistory() {
        assertEquals(0, VoltPlayer.getPingedHistoryIndex(10, 10_000));
        assertEquals(9, VoltPlayer.getPingedHistoryIndex(10, -50));
        assertEquals(-1, VoltPlayer.getPingedHistoryIndex(0, 0));
    }
}
