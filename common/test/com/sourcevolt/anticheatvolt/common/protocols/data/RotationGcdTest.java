package com.sourcevolt.anticheatvolt.common.protocols.data;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RotationGcdTest {

    @Test
    void computesGcdWithoutDiscardingFractionalDegreePrecision() {
        assertEquals(150L, RotationGcd.gcdMilliDegrees(0.15D, 0.30D));
        assertEquals(125L, RotationGcd.gcdMilliDegrees(-0.25D, 0.375D));
        assertEquals(50L, RotationGcd.gcdMilliDegrees(0.10D, -0.15D));
    }

    @Test
    void zeroAndNonFiniteInputsDoNotProduceInvalidResults() {
        assertEquals(0L, RotationGcd.gcdMilliDegrees(0.0D, 0.0D));
        assertEquals(250L, RotationGcd.gcdMilliDegrees(Double.NaN, 0.25D));
        assertEquals(0L, RotationGcd.gcdMilliDegrees(Double.POSITIVE_INFINITY, Double.NaN));
    }

    @Test
    void largeFiniteInputsRemainOverflowSafe() {
        assertEquals(Long.MAX_VALUE, RotationGcd.gcdMilliDegrees(Double.MAX_VALUE, 0.0D));
    }
}
