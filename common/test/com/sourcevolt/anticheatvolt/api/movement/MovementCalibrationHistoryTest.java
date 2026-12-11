package com.sourcevolt.anticheatvolt.api.movement;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MovementCalibrationHistoryTest {

    private MovementCalibrationHistory.Sample sample(long time, double predictedX) {
        return new MovementCalibrationHistory.Sample(time, "world", "STONE",
                predictedX, 0, 0, 0, 0, 0, 0.6, 1, 0,
                true, false, false, false, false, false);
    }

    @Test
    void storesBoundedResidualsAndComputesDistribution() {
        MovementCalibrationHistory history = new MovementCalibrationHistory(8);
        for (int i = 0; i < 10; i++) history.add(sample(i, i));
        assertEquals(8, history.size());
        assertEquals(5.5D, history.meanResidual(), 1.0E-9D);
        assertEquals(5.0D, history.percentileResidual(0.5D), 1.0E-9D);
        assertEquals(9.0D, history.percentileResidual(0.95D), 1.0E-9D);
        assertEquals(2.0D, history.snapshot().get(0).residual, 1.0E-9D);
    }

    @Test
    void rejectsOverflowedResidualsAndKeepsLargeFiniteMeanStable() {
        assertThrows(IllegalArgumentException.class, () -> new MovementCalibrationHistory.Sample(
                1, "world", "STONE", Double.MAX_VALUE, 0, 0, -Double.MAX_VALUE, 0, 0,
                0.6, 1, 0, true, false, false, false, false, false));

        MovementCalibrationHistory history = new MovementCalibrationHistory(8);
        for (int i = 0; i < 8; i++) {
            history.add(new MovementCalibrationHistory.Sample(1, "world", "STONE",
                    Double.MAX_VALUE, 0, 0, 0, 0, 0, 0.6, 1, 0,
                    true, false, false, false, false, false));
        }
        assertEquals(Double.MAX_VALUE, history.meanResidual(), 0.0D);
        assertTrue(Double.isFinite(history.percentileResidual(0.95D)));
    }

    @Test
    void validatesSampleAndPercentileBounds() {
        MovementCalibrationHistory history = new MovementCalibrationHistory();
        assertEquals(0.0D, history.meanResidual());
        assertThrows(IllegalArgumentException.class, () -> history.percentileResidual(1.1D));
        assertThrows(IllegalArgumentException.class, () -> new MovementCalibrationHistory.Sample(
                1, "world", "STONE", Double.NaN, 0, 0, 0, 0, 0, 0.6, 1, 0,
                true, false, false, false, false, false));
    }
}
