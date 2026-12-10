package com.sourcevolt.anticheatvolt.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class NegativityPlayerHistoryTest {

    @Test
    void estimatesOneWayLatencyFromRoundTripPing() {
        assertEquals(0, NegativityPlayer.estimateOneWayLatencyMillis(0));
        assertEquals(25, NegativityPlayer.estimateOneWayLatencyMillis(50));
        assertEquals(51, NegativityPlayer.estimateOneWayLatencyMillis(101));
        assertEquals(1_000, NegativityPlayer.estimateOneWayLatencyMillis(2_500));
        assertEquals(0, NegativityPlayer.estimateOneWayLatencyMillis(-50));
    }

    @Test
    void historicalRewindNeverCrossesWorldBoundaries() {
        assertEquals(true, NegativityPlayer.isSameWorld("world", "world"));
        assertEquals(false, NegativityPlayer.isSameWorld("world", "world_nether"));
        assertEquals(false, NegativityPlayer.isSameWorld("world", null));
        assertEquals(false, NegativityPlayer.isSameWorld(null, "world"));
    }

    @Test
    void zeroPingUsesNewestMovementSample() {
        assertEquals(9, NegativityPlayer.getPingedHistoryIndex(10, 0));
    }

    @Test
    void eachFiftyMillisecondsMovesOneSampleBack() {
        assertEquals(8, NegativityPlayer.getPingedHistoryIndex(10, 50));
        assertEquals(7, NegativityPlayer.getPingedHistoryIndex(10, 100));
        assertEquals(5, NegativityPlayer.getPingedHistoryIndex(10, 200));
    }

    @Test
    void largeOrNegativePingStaysWithinAvailableHistory() {
        assertEquals(0, NegativityPlayer.getPingedHistoryIndex(10, 10_000));
        assertEquals(9, NegativityPlayer.getPingedHistoryIndex(10, -50));
        assertEquals(-1, NegativityPlayer.getPingedHistoryIndex(0, 0));
    }
}
