package com.sourcevolt.anticheatvolt.common.protocols.data;

/** Requires a sustained, stable airborne vertical-delta pattern before flagging. */
public final class StableVerticalDeltaWindow {
    private static final double MIN_DELTA = 0.05D;
    private static final double TOLERANCE = 1.0E-6D;
    private static final int MAX_STREAK = 32;

    private double previousMagnitude = Double.NaN;
    private int streak;
    private String world;

    public synchronized int record(double deltaY, boolean onGround, String worldName) {
        if (!Double.isFinite(deltaY) || onGround || worldName == null
                || worldName.isBlank() || Math.abs(deltaY) < MIN_DELTA) {
            reset();
            return 0;
        }
        if (world != null && !world.equals(worldName)) reset();
        world = worldName;

        double magnitude = Math.abs(deltaY);
        if (Double.isFinite(previousMagnitude)
                && Math.abs(magnitude - previousMagnitude) <= TOLERANCE) {
            streak = Math.min(MAX_STREAK, streak + 1);
        } else {
            streak = 0;
        }
        previousMagnitude = magnitude;
        return streak;
    }

    public synchronized void reset() {
        previousMagnitude = Double.NaN;
        streak = 0;
        world = null;
    }
}
