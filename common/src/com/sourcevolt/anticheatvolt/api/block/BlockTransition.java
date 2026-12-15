package com.sourcevolt.anticheatvolt.api.block;

import java.util.concurrent.TimeUnit;

import com.sourcevolt.anticheatvolt.api.item.Material;

/** Short-lived block compensation interval. */
public class BlockTransition {

    private final long begin, end;
    private final Material old, next;
    private final int x, y, z;
    private final boolean monotonic;

    /**
     * Creates a wall-clock interval, preserving the historical public API
     * semantics for external callers.
     */
    public BlockTransition(long begin, long end, Material old, Material next, int x, int y, int z) {
        this(begin, end, old, next, x, y, z, false);
    }

    private BlockTransition(long begin, long end, Material old, Material next,
            int x, int y, int z, boolean monotonic) {
        this.begin = begin;
        this.end = end;
        this.old = old;
        this.next = next;
        this.x = x;
        this.y = y;
        this.z = z;
        this.monotonic = monotonic;
    }

    /**
     * Creates an internal monotonic interval. Its timestamps must be derived
     * from System.nanoTime(); public legacy construction remains wall-clock based.
     */
    public static BlockTransition monotonic(long beginNanos, long endNanos,
            Material old, Material next, int x, int y, int z) {
        return new BlockTransition(beginNanos, endNanos, old, next, x, y, z, true);
    }

    public long getBegin() { return begin; }
    public long getEnd() { return end; }
    public Material getNext() { return next; }
    public Material getOld() { return old; }

    public boolean expired() {
        return expiredAt(monotonic ? System.nanoTime() : System.currentTimeMillis());
    }

    /** End is exclusive. The clock domain matches the constructor/factory used. */
    public boolean expiredAt(long currentTime) {
        return monotonic ? currentTime - end >= 0L : currentTime >= end;
    }

    public int getX() { return x; }
    public int getY() { return y; }
    public int getZ() { return z; }

    public boolean concern(int x, int y, int z) {
        return getX() == x && getY() == y && getZ() == z;
    }

    /** Converts a positive millisecond duration to a bounded monotonic deadline. */
    public static long deadlineAfterMillis(long nowNanos, long durationMillis) {
        if (durationMillis <= 0L) {
            throw new IllegalArgumentException("Duration must be positive");
        }
        long durationNanos = TimeUnit.MILLISECONDS.toNanos(durationMillis);
        // nanoTime comparisons are defined for intervals shorter than 2^63 ns.
        durationNanos = Math.min(durationNanos, Long.MAX_VALUE / 2L);
        return nowNanos + durationNanos;
    }
}
