package com.sourcevolt.anticheatvolt.api.movement;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Fixed-capacity chronological history of final Paper PlayerMoveEvent destinations, cancellation outcomes and pose-specific eye-height snapshots.
 * All methods are synchronized because packet observers and Paper callbacks
 * may inspect the same player state from different execution contexts.
 */
public final class MovementHistory {
    public static final int DEFAULT_CAPACITY = 40;
    private final Frame[] frames;
    private int next;
    private int size;

    public MovementHistory() { this(DEFAULT_CAPACITY); }

    public MovementHistory(int capacity) {
        if (capacity < 2 || capacity > 512) throw new IllegalArgumentException("Capacity must be between 2 and 512");
        frames = new Frame[capacity];
    }

    public synchronized void add(Frame frame) {
        if (frame == null) throw new IllegalArgumentException("Frame cannot be null");
        if (size > 0) {
            Frame latest = frames[(next - 1 + frames.length) % frames.length];
            // System.nanoTime() is monotonic, but its effective resolution is
            // platform-dependent. Preserve insertion order when two callbacks
            // receive the same timestamp instead of silently dropping a move.
            if (frame.tick < latest.tick || frame.timestampNanos < latest.timestampNanos) return;
            if (!latest.world.equals(frame.world)) clear();
        }
        frames[next] = frame;
        next = (next + 1) % frames.length;
        if (size < frames.length) size++;
    }

    public synchronized Frame latest() {
        return size == 0 ? null : frames[(next - 1 + frames.length) % frames.length];
    }

    /** Returns the newest frame at or before the requested monotonic timestamp. */
    public synchronized Frame atOrBefore(long timestampNanos) {
        for (int i = 0; i < size; i++) {
            Frame frame = frames[(next - 1 - i + frames.length) % frames.length];
            if (frame.timestampNanos <= timestampNanos) return frame;
        }
        return null;
    }

    public synchronized List<Frame> snapshot() {
        List<Frame> result = new ArrayList<>(size);
        int start = (next - size + frames.length) % frames.length;
        for (int i = 0; i < size; i++) result.add(frames[(start + i) % frames.length]);
        return Collections.unmodifiableList(result);
    }

    public synchronized int size() { return size; }
    public synchronized int capacity() { return frames.length; }

    public synchronized void clear() {
        java.util.Arrays.fill(frames, null);
        next = 0;
        size = 0;
    }

    public static final class Frame {
        public final long tick, timestampNanos;
        public final String world;
        public final double x, y, z, deltaX, deltaY, deltaZ, eyeHeight;
        public final float yaw, pitch;
        public final boolean onGround, cancelled;

        public Frame(long tick, long timestampNanos, String world, double x, double y, double z,
                     double deltaX, double deltaY, double deltaZ, float yaw, float pitch,
                     boolean onGround, boolean cancelled) {
            this(tick, timestampNanos, world, x, y, z, deltaX, deltaY, deltaZ,
                    yaw, pitch, onGround, cancelled, 1.62D);
        }

        public Frame(long tick, long timestampNanos, String world, double x, double y, double z,
                     double deltaX, double deltaY, double deltaZ, float yaw, float pitch,
                     boolean onGround, boolean cancelled, double eyeHeight) {
            if (tick < 0 || world == null || world.isEmpty()
                    || !finite(x, y, z, deltaX, deltaY, deltaZ, yaw, pitch, eyeHeight)
                    || eyeHeight < 0.0D || eyeHeight > 3.0D) {
                throw new IllegalArgumentException("Invalid movement frame");
            }
            this.tick = tick; this.timestampNanos = timestampNanos; this.world = world;
            this.x = x; this.y = y; this.z = z; this.deltaX = deltaX; this.deltaY = deltaY;
            this.deltaZ = deltaZ; this.yaw = yaw; this.pitch = pitch;
            this.onGround = onGround; this.cancelled = cancelled; this.eyeHeight = eyeHeight;
        }

        private static boolean finite(double... values) {
            for (double value : values) if (!Double.isFinite(value)) return false;
            return true;
        }
    }
}