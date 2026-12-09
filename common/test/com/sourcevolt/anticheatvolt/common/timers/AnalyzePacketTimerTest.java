package com.sourcevolt.anticheatvolt.common.timers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

class AnalyzePacketTimerTest {

    @Test
    void usesSafeFallbackWhenTpsSamplesAreMissingOrMalformed() {
        assertEquals(90, AnalyzePacketTimer.getTpsAdjustedFlying(100, 80, null));
        assertEquals(90, AnalyzePacketTimer.getTpsAdjustedFlying(100, 80, new double[] { 20.0D }));
        assertEquals(90, AnalyzePacketTimer.getTpsAdjustedFlying(100, 80, new double[] { Double.NaN, 20.0D }));
        assertEquals(90, AnalyzePacketTimer.getTpsAdjustedFlying(100, 80, new double[] { 20.0D, Double.POSITIVE_INFINITY }));
    }

    @Test
    void selectsTpsAdjustmentOnlyForFiniteSamples() {
        assertEquals(92, AnalyzePacketTimer.getTpsAdjustedFlying(100, 80, new double[] { 19.0D, 20.0D }));
        assertEquals(90, AnalyzePacketTimer.getTpsAdjustedFlying(100, 80, new double[] { 20.0D, 20.4D }));
    }

    @Test
    void negativePingCannotIncreaseFlyingScore() {
        assertEquals(100, AnalyzePacketTimer.getTpsAdjustedFlying(100, -50, new double[] { 19.0D, 20.0D }));
    }

    @Test
    void regenRollbackDamageWorkIsBounded() {
        assertEquals(0, AnalyzePacketTimer.getRegenDamageIterations(0));
        assertEquals(0, AnalyzePacketTimer.getRegenDamageIterations(20));
        assertEquals(1, AnalyzePacketTimer.getRegenDamageIterations(21));
        assertEquals(40, AnalyzePacketTimer.getRegenDamageIterations(10_000));
    }

    @Test
    void mostClicksPerSecondNeverDecreases() {
        assertEquals(25, AnalyzePacketTimer.updatedMostClicks(20, 25));
        assertEquals(25, AnalyzePacketTimer.updatedMostClicks(25, 20));
        assertEquals(0, AnalyzePacketTimer.updatedMostClicks(0, -10));
    }

    @Test
    void nullHeldItemIsNotMistakenForBow() {
        assertFalse(AnalyzePacketTimer.isBowInHand(null));
    }
}
