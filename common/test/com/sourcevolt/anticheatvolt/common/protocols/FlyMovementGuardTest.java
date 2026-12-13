package com.sourcevolt.anticheatvolt.common.protocols;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FlyMovementGuardTest {

    @Test
    void onlyRepeatedPositionPacketsFromAuthoritativelyAirbornePlayersCanAccumulate() {
        assertTrue(Fly.shouldAccumulateAirborneY(true, false, false, false, 0, 64.0D, 64.0D, 0.05D, false));
    }

    @Test
    void ignoresLookOnlyOrGroundOnlyPackets() {
        assertFalse(Fly.shouldAccumulateAirborneY(false, false, false, false, 0, 64.0D, 64.0D, 0.05D, false));
    }

    @Test
    void ignoresClientGroundClaims() {
        assertFalse(Fly.shouldAccumulateAirborneY(true, true, false, false, 0, 64.0D, 64.0D, 0.05D, false));
    }

    @Test
    void ignoresPacketsWhenPaperConfirmsGroundContact() {
        assertFalse(Fly.shouldAccumulateAirborneY(true, false, true, false, 0, 64.0D, 64.0D, 0.05D, false));
    }

    @Test
    void ignoresTeleportAndInvincibilityWindows() {
        assertFalse(Fly.shouldAccumulateAirborneY(true, false, false, true, 0, 64.0D, 64.0D, 0.05D, false));
        assertFalse(Fly.shouldAccumulateAirborneY(true, false, false, false, 1, 64.0D, 64.0D, 0.05D, false));
    }

    @Test
    void ignoresRepeatedYWhenSolidSupportRemainsImmediatelyBelowFeet() {
        assertFalse(Fly.shouldAccumulateAirborneY(true, false, false, false,
                0, 64.0D, 64.0D, 0.05D, true));
    }

    @Test
    void onlyEvaluatesGroundClaimsWhenPaperConfirmsAirborneState() {
        assertTrue(Fly.shouldEvaluateClientGroundClaim(true, true, false, false, 0));
        assertFalse(Fly.shouldEvaluateClientGroundClaim(true, true, true, false, 0));
        assertFalse(Fly.shouldEvaluateClientGroundClaim(false, true, false, false, 0));
    }

    @Test
    void ignoresGroundClaimsDuringTeleportAndInvincibilityWindows() {
        assertFalse(Fly.shouldEvaluateClientGroundClaim(true, true, false, true, 0));
        assertFalse(Fly.shouldEvaluateClientGroundClaim(true, true, false, false, 1));
    }

    @Test
    void requiresRepeatedYAndNearZeroTheoreticalVelocity() {
        assertFalse(Fly.shouldAccumulateAirborneY(true, false, false, false, 0, 64.0D, 64.01D, 0.05D, false));
        assertFalse(Fly.shouldAccumulateAirborneY(true, false, false, false, 0, 64.0D, 64.0D, 0.1D, false));
    }
}
