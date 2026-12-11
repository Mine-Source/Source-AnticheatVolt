package com.sourcevolt.anticheatvolt.common.protocols.data;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TinyVerticalDeltaWindowTest {

    @Test
    void countsOnlyConsecutiveTinyNonZeroAirborneDeltas() {
        TinyVerticalDeltaWindow window = new TinyVerticalDeltaWindow();

        assertEquals(1, window.record(0.00001D, false, "world"));
        assertEquals(2, window.record(-0.00002D, false, "world"));
        assertEquals(3, window.record(0.00003D, false, "world"));
        assertEquals(0, window.record(0.001D, false, "world"));
    }

    @Test
    void resetsForGroundedZeroInvalidOrEnvironmentalSamples() {
        TinyVerticalDeltaWindow window = new TinyVerticalDeltaWindow();
        window.record(0.00001D, false, "world");
        assertEquals(0, window.record(0.00001D, true, "world"));
        assertEquals(0, window.record(0.0D, false, "world"));
        assertEquals(0, window.record(Double.NaN, false, "world"));
        assertEquals(0, window.record(Double.POSITIVE_INFINITY, false, "world"));
        assertEquals(0, window.record(0.00001D, false, "world"));
    }

    @Test
    void resetsAcrossWorldChangesAndCapsTheStreak() {
        TinyVerticalDeltaWindow window = new TinyVerticalDeltaWindow();
        window.record(0.00001D, false, "world-a");
        assertEquals(2, window.record(0.00001D, false, "world-a"));
        assertEquals(1, window.record(0.00001D, false, "world-b"));
        int streak = 1;
        for (int i = 0; i < 100; i++) {
            streak = window.record(0.00001D, false, "world-b");
        }
        assertEquals(32, streak);
    }
}
