package com.sourcevolt.anticheatvolt.api.movement;

/**
 * Conservative sequence analyzer for repeated upward placements directly
 * beneath a player. It emits evidence only; it never applies sanctions.
 */
public final class ScaffoldRiseAnalyzer {
    public static final int REQUIRED_CONSECUTIVE_RISES = 4;
    private static final long MAX_SEQUENCE_NANOS = 2_000_000_000L;
    private static final long MAX_GAP_NANOS = 750_000_000L;
    private static final double MIN_VERTICAL_RISE = 0.35D;
    private static final double MAX_VERTICAL_RISE = 1.30D;
    private static final double MAX_HORIZONTAL_DRIFT = 0.30D;

    private BlockPlacementHistory.Frame previous;
    private long firstRiseTimestamp;
    private int consecutiveRises;

    public synchronized Finding accept(BlockPlacementHistory.Frame frame) {
        if (frame == null) throw new IllegalArgumentException("Placement frame cannot be null");
        if (!isDirectlyUnderFoot(frame)) {
            reset();
            previous = frame;
            return null;
        }
        if (previous == null || !previous.world.equals(frame.world)) {
            reset();
            previous = frame;
            return null;
        }

        long gap = frame.timestampNanos - previous.timestampNanos;
        double verticalRise = frame.playerY - previous.playerY;
        double dx = frame.playerX - previous.playerX;
        double dz = frame.playerZ - previous.playerZ;
        double horizontalDrift = Math.sqrt(dx * dx + dz * dz);
        if (gap > 0L && gap <= MAX_GAP_NANOS
                && verticalRise >= MIN_VERTICAL_RISE && verticalRise <= MAX_VERTICAL_RISE
                && horizontalDrift <= MAX_HORIZONTAL_DRIFT) {
            if (consecutiveRises == 0) firstRiseTimestamp = previous.timestampNanos;
            consecutiveRises++;
        } else {
            consecutiveRises = 0;
            firstRiseTimestamp = 0L;
        }
        previous = frame;

        if (consecutiveRises >= REQUIRED_CONSECUTIVE_RISES
                && frame.timestampNanos - firstRiseTimestamp <= MAX_SEQUENCE_NANOS) {
            Finding finding = new Finding(consecutiveRises, verticalRise, horizontalDrift, frame);
            reset();
            previous = frame;
            return finding;
        }
        return null;
    }

    private boolean isDirectlyUnderFoot(BlockPlacementHistory.Frame frame) {
        if (frame.onGround) return false;
        int playerBlockX = floor(frame.playerX);
        int playerBlockY = floor(frame.playerY);
        int playerBlockZ = floor(frame.playerZ);
        return frame.blockX == playerBlockX
                && frame.blockZ == playerBlockZ
                && frame.blockY == playerBlockY - 1;
    }

    public synchronized void reset() {
        previous = null;
        firstRiseTimestamp = 0L;
        consecutiveRises = 0;
    }

    public synchronized int getConsecutiveRises() {
        return consecutiveRises;
    }

    private static int floor(double coordinate) {
        if (!Double.isFinite(coordinate) || coordinate < Integer.MIN_VALUE || coordinate > Integer.MAX_VALUE) {
            return Integer.MIN_VALUE;
        }
        return (int) Math.floor(coordinate);
    }

    public static final class Finding {
        public final int consecutiveRises;
        public final double lastVerticalRise, horizontalDrift;
        public final BlockPlacementHistory.Frame lastPlacement;

        private Finding(int consecutiveRises, double lastVerticalRise, double horizontalDrift,
                BlockPlacementHistory.Frame lastPlacement) {
            this.consecutiveRises = consecutiveRises;
            this.lastVerticalRise = lastVerticalRise;
            this.horizontalDrift = horizontalDrift;
            this.lastPlacement = lastPlacement;
        }

        public int confidence() {
            return Math.min(95, 70 + Math.max(0, consecutiveRises - REQUIRED_CONSECUTIVE_RISES) * 5);
        }

        public long severity() {
            return Math.max(1, consecutiveRises - REQUIRED_CONSECUTIVE_RISES + 1);
        }
    }
}
