package com.sourcevolt.anticheatvolt.universal.ban;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BanUtilsTest {
    @Test
    void requiresActualReliabilityToMeetOrExceedConfiguredThreshold() {
        assertFalse(BanUtils.meetsReliabilityThreshold(80, 79));
        assertTrue(BanUtils.meetsReliabilityThreshold(80, 80));
        assertTrue(BanUtils.meetsReliabilityThreshold(80, 95));
        assertFalse(BanUtils.meetsReliabilityThreshold(101, 100));
    }
}
