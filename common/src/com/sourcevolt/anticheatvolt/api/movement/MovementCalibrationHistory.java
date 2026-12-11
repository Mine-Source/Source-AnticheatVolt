package com.sourcevolt.anticheatvolt.api.movement;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Bounded shadow-prediction residuals; samples never trigger detections. */
public final class MovementCalibrationHistory {
    public static final int DEFAULT_CAPACITY = 256;
    private final Sample[] samples;
    private int next;
    private int size;

    public MovementCalibrationHistory() { this(DEFAULT_CAPACITY); }

    public MovementCalibrationHistory(int capacity) {
        if (capacity < 8 || capacity > 4096) throw new IllegalArgumentException("Invalid calibration capacity");
        samples = new Sample[capacity];
    }

    public synchronized void add(Sample sample) {
        if (sample == null) throw new IllegalArgumentException("Sample cannot be null");
        samples[next] = sample;
        next = (next + 1) % samples.length;
        if (size < samples.length) size++;
    }

    public synchronized List<Sample> snapshot() {
        List<Sample> result = new ArrayList<>(size);
        int start = (next - size + samples.length) % samples.length;
        for (int i = 0; i < size; i++) result.add(samples[(start + i) % samples.length]);
        return Collections.unmodifiableList(result);
    }

    public synchronized double meanResidual() {
        if (size == 0) return 0.0D;
        // Incremental mean avoids overflowing an otherwise valid bounded
        // residual window when several large, finite samples are present.
        double mean = 0.0D;
        int count = 0;
        for (Sample sample : snapshot()) {
            count++;
            mean += (sample.residual - mean) / count;
        }
        return mean;
    }

    public synchronized double percentileResidual(double percentile) {
        if (!Double.isFinite(percentile) || percentile < 0.0D || percentile > 1.0D) {
            throw new IllegalArgumentException("Percentile must be in [0, 1]");
        }
        if (size == 0) return 0.0D;
        double[] values = snapshot().stream().mapToDouble(sample -> sample.residual).sorted().toArray();
        int index = (int) Math.ceil(percentile * values.length) - 1;
        return values[Math.max(0, Math.min(values.length - 1, index))];
    }

    public synchronized int size() { return size; }
    public int capacity() { return samples.length; }

    public synchronized void clear() {
        java.util.Arrays.fill(samples, null);
        next = 0;
        size = 0;
    }

    public static final class Sample {
        public final long timestampNanos;
        public final String world, supportMaterial;
        public final double predictedX, predictedY, predictedZ;
        public final double observedX, observedY, observedZ;
        public final double residual, surfaceFriction, forwardInput, strafeInput;
        public final boolean onGround, inWater, climbing, sprinting, sneaking, jumping;

        public Sample(long timestampNanos, String world, String supportMaterial,
                double predictedX, double predictedY, double predictedZ,
                double observedX, double observedY, double observedZ,
                double surfaceFriction, double forwardInput, double strafeInput,
                boolean onGround, boolean inWater, boolean climbing,
                boolean sprinting, boolean sneaking, boolean jumping) {
            if (world == null || world.isBlank() || supportMaterial == null || supportMaterial.isBlank()
                    || !finite(predictedX, predictedY, predictedZ, observedX, observedY, observedZ,
                            surfaceFriction, forwardInput, strafeInput)
                    || surfaceFriction < 0.0D || surfaceFriction > 1.2D
                    || forwardInput < -1.0D || forwardInput > 1.0D
                    || strafeInput < -1.0D || strafeInput > 1.0D) {
                throw new IllegalArgumentException("Invalid movement calibration sample");
            }
            this.timestampNanos = timestampNanos; this.world = world; this.supportMaterial = supportMaterial;
            this.predictedX = predictedX; this.predictedY = predictedY; this.predictedZ = predictedZ;
            this.observedX = observedX; this.observedY = observedY; this.observedZ = observedZ;
            double dx = predictedX - observedX, dy = predictedY - observedY, dz = predictedZ - observedZ;
            this.residual = Math.hypot(Math.hypot(dx, dy), dz);
            if (!Double.isFinite(this.residual)) {
                throw new IllegalArgumentException("Movement calibration residual exceeds the finite numeric range");
            }
            this.surfaceFriction = surfaceFriction; this.forwardInput = forwardInput; this.strafeInput = strafeInput;
            this.onGround = onGround; this.inWater = inWater; this.climbing = climbing;
            this.sprinting = sprinting; this.sneaking = sneaking; this.jumping = jumping;
        }

        private static boolean finite(double... values) {
            for (double value : values) if (!Double.isFinite(value)) return false;
            return true;
        }
    }
}
