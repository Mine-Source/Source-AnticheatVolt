package com.sourcevolt.anticheatvolt.api.movement;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Bounded server-observed block-placement history used by movement checks. */
public final class BlockPlacementHistory {
    public static final int DEFAULT_CAPACITY = 32;
    private final Frame[] frames;
    private int next;
    private int size;

    public BlockPlacementHistory() { this(DEFAULT_CAPACITY); }

    public BlockPlacementHistory(int capacity) {
        if (capacity < 4 || capacity > 256) throw new IllegalArgumentException("Capacity must be between 4 and 256");
        frames = new Frame[capacity];
    }

    public synchronized boolean add(Frame frame) {
        if (frame == null) throw new IllegalArgumentException("Frame cannot be null");
        Frame latest = latest();
        if (latest != null && !latest.world.equals(frame.world)) clear();
        latest = latest();
        if (latest != null && frame.timestampNanos <= latest.timestampNanos) return false;
        frames[next] = frame;
        next = (next + 1) % frames.length;
        if (size < frames.length) size++;
        return true;
    }

    public synchronized Frame latest() {
        return size == 0 ? null : frames[(next - 1 + frames.length) % frames.length];
    }

    public synchronized List<Frame> snapshot() {
        List<Frame> result = new ArrayList<>(size);
        int start = (next - size + frames.length) % frames.length;
        for (int i = 0; i < size; i++) result.add(frames[(start + i) % frames.length]);
        return Collections.unmodifiableList(result);
    }

    public synchronized void clear() {
        java.util.Arrays.fill(frames, null);
        next = 0;
        size = 0;
    }

    public synchronized int size() { return size; }
    public int capacity() { return frames.length; }

    public static final class Frame {
        public final long timestampNanos;
        public final String world, material;
        public final int blockX, blockY, blockZ;
        public final double playerX, playerY, playerZ;
        public final float yaw, pitch;
        public final boolean onGround;

        public Frame(long timestampNanos, String world, String material,
                int blockX, int blockY, int blockZ,
                double playerX, double playerY, double playerZ,
                float yaw, float pitch, boolean onGround) {
            if (world == null || world.isBlank() || material == null || material.isBlank()
                    || !Double.isFinite(playerX) || !Double.isFinite(playerY) || !Double.isFinite(playerZ)
                    || !Float.isFinite(yaw) || !Float.isFinite(pitch)) {
                throw new IllegalArgumentException("Invalid placement history frame");
            }
            this.timestampNanos = timestampNanos; this.world = world; this.material = material;
            this.blockX = blockX; this.blockY = blockY; this.blockZ = blockZ;
            this.playerX = playerX; this.playerY = playerY; this.playerZ = playerZ;
            this.yaw = yaw; this.pitch = pitch; this.onGround = onGround;
        }
    }
}
