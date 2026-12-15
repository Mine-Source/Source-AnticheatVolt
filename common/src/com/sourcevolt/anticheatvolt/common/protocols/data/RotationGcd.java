package com.sourcevolt.anticheatvolt.common.protocols.data;

/** Fixed-point GCD helpers for quantized rotation deltas, expressed in milli-degrees. */
public final class RotationGcd {
    private static final double SCALE = 1_000.0D;

    private RotationGcd() {}

    public static long gcdMilliDegrees(double firstDegrees, double secondDegrees) {
        if (!Double.isFinite(firstDegrees) || !Double.isFinite(secondDegrees)) return 0L;
        long first = toMilliDegrees(firstDegrees);
        long second = toMilliDegrees(secondDegrees);
        while (second != 0L) {
            long remainder = first % second;
            first = second;
            second = remainder;
        }
        return first;
    }

    private static long toMilliDegrees(double degrees) {
        if (!Double.isFinite(degrees)) return 0L;
        double scaled = Math.abs(degrees) * SCALE;
        if (scaled >= Long.MAX_VALUE) return Long.MAX_VALUE;
        return Math.round(scaled);
    }
}
