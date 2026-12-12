package com.sourcevolt.anticheatvolt.common.protocols;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.Test;

class TimerTest {

    @Test
    void averageRetainsFractionalPacketRates() {
        assertEquals(20.5D, Timer.averagePacketsPerWindow(Arrays.asList(20, 21)), 1.0E-9D);
        assertEquals(21.0D, Timer.averagePacketsPerWindow(Arrays.asList(20, 21, 22)), 1.0E-9D);
    }

    @Test
    void averageIgnoresMissingSamplesInsteadOfTreatingThemAsZero() {
        assertEquals(20.0D, Timer.averagePacketsPerWindow(Arrays.asList(20, null)), 1.0E-9D);
        assertEquals(0.0D, Timer.averagePacketsPerWindow(Arrays.asList(null, null)));
    }

    @Test
    void medianRetainsHalfPacketValues() {
        assertEquals(20.5D, Timer.medianPacketsPerWindow(Arrays.asList(20, 21)), 1.0E-9D);
        assertEquals(20.5D, Timer.medianPacketsPerWindow(Arrays.asList(19, 20, 21, 22)), 1.0E-9D);
    }

    @Test
    void averageHandlesEmptyAndLargeWindows() {
        assertEquals(0.0D, Timer.averagePacketsPerWindow(Collections.emptyList()));
        assertEquals(1_573_741_823.5D,
                Timer.averagePacketsPerWindow(Arrays.asList(Integer.MAX_VALUE, 1_000_000_000)), 1.0E-6D);
    }
}
