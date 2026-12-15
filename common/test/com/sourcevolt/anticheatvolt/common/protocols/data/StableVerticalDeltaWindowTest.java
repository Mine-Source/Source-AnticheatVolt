package com.sourcevolt.anticheatvolt.common.protocols.data;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StableVerticalDeltaWindowTest {

    @Test
    void requiresFiveConsecutiveMatchingAirborneDeltas() {
        StableVerticalDeltaWindow window = new StableVerticalDeltaWindow();

        assertEquals(0, window.record(0.125D, false, "world"));
        assertEquals(1, window.record(-0.125D, false, "world"));
        assertEquals(2, window.record(0.125D, false, "world"));
        assertEquals(3, window.record(-0.125D, false, "world"));
        assertEquals(4, window.record(0.125D, false, "world"));
    }

    @Test
    void groundedAndSmallMovementResetThePattern() {
        StableVerticalDeltaWindow window = new StableVerticalDeltaWindow();
        window.record(0.125D, false, "world");
        window.record(0.125D, false, "world");
        assertEquals(0, window.record(0.125D, true, "world"));
        assertEquals(0, window.record(0.125D, false, "world"));
        assertEquals(0, window.record(0.01D, false, "world"));
        assertEquals(0, window.record(0.125D, false, "world"));
    }

    @Test
    void worldChangesAndInvalidNumbersResetThePattern() {
        StableVerticalDeltaWindow window = new StableVerticalDeltaWindow();
        window.record(0.125D, false, "world-a");
        window.record(0.125D, false, "world-a");
        assertEquals(0, window.record(0.125D, false, "world-b"));
        assertEquals(0, window.record(Double.NaN, false, "world-b"));
        assertEquals(0, window.record(0.125D, false, "world-b"));
    }

    @Test
    void toleratesOnlySmallFloatingPointNoiseAndCapsTheStreak() {
        StableVerticalDeltaWindow window = new StableVerticalDeltaWindow();
        window.record(0.125D, false, "world");
        assertEquals(1, window.record(0.1250005D, false, "world"));
        int streak = 1;
        for (int i = 0; i < 100; i++) {
            streak = window.record(0.1250005D, false, "world");
        }
        assertEquals(32, streak);
        assertEquals(0, window.record(0.126D, false, "world"));
    }
}
