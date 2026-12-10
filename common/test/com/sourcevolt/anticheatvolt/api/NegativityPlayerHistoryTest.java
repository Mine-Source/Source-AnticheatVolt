package com.sourcevolt.anticheatvolt.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class NegativityPlayerHistoryTest {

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
