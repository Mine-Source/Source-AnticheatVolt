package com.sourcevolt.anticheatvolt.common.protocols;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FlyMovementRegressionTest {

    @Test
    void repeatedAirborneYIsSuspiciousOnlyWhenNoSolidSupportExistsBelowFeet() {
        assertTrue(Fly.shouldAccumulateAirborneY(true, false, false, false,
                0, 64.0, 64.0, 0.01, false));
        assertFalse(Fly.shouldAccumulateAirborneY(true, false, false, false,
                0, 64.0, 64.0, 0.01, true));
    }

    @Test
    void airborneYStillRequiresIndependentServerAndPacketEvidence() {
        assertFalse(Fly.shouldAccumulateAirborneY(false, false, false, false,
                0, 64.0, 64.0, 0.01, false));
        assertFalse(Fly.shouldAccumulateAirborneY(true, true, false, false,
                0, 64.0, 64.0, 0.01, false));
        assertFalse(Fly.shouldAccumulateAirborneY(true, false, true, false,
                0, 64.0, 64.0, 0.01, false));
        assertFalse(Fly.shouldAccumulateAirborneY(true, false, false, true,
                0, 64.0, 64.0, 0.01, false));
        assertFalse(Fly.shouldAccumulateAirborneY(true, false, false, false,
                1, 64.0, 64.0, 0.01, false));
        assertFalse(Fly.shouldAccumulateAirborneY(true, false, false, false,
                0, 64.0, 64.01, 0.01, false));
        assertFalse(Fly.shouldAccumulateAirborneY(true, false, false, false,
                0, 64.0, 64.0, 0.2, false));
    }
}
