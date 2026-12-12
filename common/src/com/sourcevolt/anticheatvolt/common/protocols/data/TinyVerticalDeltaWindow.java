package com.sourcevolt.anticheatvolt.common.protocols.data;

/** Counts consecutive, tiny, non-zero airborne vertical deltas in one world. */
public final class TinyVerticalDeltaWindow {
    private static final double MAX_DELTA = 1.0E-4D;
    private static final int MAX_STREAK = 32;

    private int streak;
    private String world;

    public synchronized int record(double deltaY, boolean onGround, String worldName) {
        double magnitude = Math.abs(deltaY);
        if (!Double.isFinite(deltaY) || onGround || magnitude == 0.0D
                || magnitude >= MAX_DELTA || worldName == null || worldName.isBlank()) {
            reset();
            return 0;
        }
        if (world != null && !world.equals(worldName)) reset();
        world = worldName;
        streak = Math.min(MAX_STREAK, streak + 1);
        return streak;
    }

    public synchronized void reset() {
        streak = 0;
        world = null;
    }
}
