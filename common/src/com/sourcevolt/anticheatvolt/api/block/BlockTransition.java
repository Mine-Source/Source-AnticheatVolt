package com.sourcevolt.anticheatvolt.api.block;

import java.util.concurrent.TimeUnit;

import com.sourcevolt.anticheatvolt.api.item.Material;

/**
 * Short-lived block compensation interval.
 *
 * <p>Begin/end values are monotonic nanosecond deadlines. Callers should use
 * {@link #expired()} or pass a {@link System#nanoTime()} value to
 * {@link #expiredAt(long)} rather than interpreting these values as wall time.</p>
 */
public class BlockTransition {

    private final long begin, end;
    private final Material old, next;
    private final int x, y, z;

    public BlockTransition(long begin, long end, Material old, Material next, int x, int y, int z) {
        this.begin = begin;
        this.end = end;
        this.old = old;
        this.next = next;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public long getBegin() { return begin; }
    public long getEnd() { return end; }
    public Material getNext() { return next; }
    public Material getOld() { return old; }

    public boolean expired() {
        return expiredAt(System.nanoTime());
    }

    /** End is exclusive; subtraction keeps comparisons safe across nanoTime's signed origin. */
    public boolean expiredAt(long currentTimeNanos) {
        return currentTimeNanos - end >= 0L;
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
