package com.sourcevolt.anticheatvolt.api.protocols;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Per-player, per-check evidence and decaying violation levels.
 * Evidence is server-timestamped and bounded; it is not a punishment engine.
 */
public final class ViolationLedger {
    public static final int MAX_CHECKS = 128;
    public static final int MAX_EVIDENCE_PER_CHECK = 16;
    public static final long DEFAULT_HALF_LIFE_NANOS = 120_000_000_000L;

    private final Map<String, CheckState> checks = new HashMap<>();
    private final long halfLifeNanos;

    public ViolationLedger() {
        this(DEFAULT_HALF_LIFE_NANOS);
    }

    public ViolationLedger(long halfLifeNanos) {
        if (halfLifeNanos < 1_000_000L || halfLifeNanos > 86_400_000_000_000L) {
            throw new IllegalArgumentException("Violation half-life must be between 1ms and 24h");
        }
        this.halfLifeNanos = halfLifeNanos;
    }

    public synchronized Snapshot record(String checkName, int confidence, long severity,
            String proof, long timestampNanos) {
        validateCheckName(checkName);
        if (confidence < 0 || confidence > 100 || severity < 1 || severity > 100 || proof == null) {
            throw new IllegalArgumentException("Invalid violation evidence");
        }
        String key = checkName;
        CheckState state = checks.get(key);
        if (state == null) {
            if (checks.size() >= MAX_CHECKS) {
                String oldest = checks.entrySet().stream()
                        .min((a, b) -> Long.compare(a.getValue().lastTimestamp, b.getValue().lastTimestamp))
                        .map(Map.Entry::getKey).orElse(null);
                if (oldest != null) checks.remove(oldest);
            }
            state = new CheckState();
            checks.put(key, state);
        }
        if (timestampNanos < state.lastTimestamp) {
            // A delayed packet callback must not make a snapshot appear newer
            // than the evidence timestamp or roll the visible VL backwards.
            return snapshot(key, state, state.lastTimestamp);
        }
        state.level = decay(state.level, state.lastTimestamp, timestampNanos);
        double contribution = severity * (confidence / 100.0D);
        state.level = Math.min(1_000.0D, state.level + contribution);
        state.lastTimestamp = timestampNanos;
        state.lastConfidence = confidence;
        String boundedProof = proof.length() > 512 ? proof.substring(0, 512) : proof;
        state.evidence.addLast(new Evidence(key, confidence, severity, contribution, boundedProof, timestampNanos));
        while (state.evidence.size() > MAX_EVIDENCE_PER_CHECK) state.evidence.removeFirst();
        return snapshot(key, state, timestampNanos);
    }

    public synchronized Snapshot get(String checkName, long nowNanos) {
        validateCheckName(checkName);
        CheckState state = checks.get(checkName);
        return state == null ? new Snapshot(checkName, 0.0D, 0, 0L, Collections.emptyList())
                : snapshot(checkName, state, nowNanos);
    }

    public synchronized Map<String, Snapshot> snapshot(long nowNanos) {
        Map<String, Snapshot> result = new HashMap<>();
        checks.forEach((key, state) -> result.put(key, snapshot(key, state, nowNanos)));
        return Collections.unmodifiableMap(result);
    }

    public synchronized void clear() {
        checks.clear();
    }

    public synchronized int checkCount() {
        return checks.size();
    }

    private static void validateCheckName(String checkName) {
        if (checkName == null || checkName.isBlank() || checkName.length() > 160) {
            throw new IllegalArgumentException("Check name must contain 1 to 160 characters");
        }
    }

    private Snapshot snapshot(String key, CheckState state, long nowNanos) {
        double level = decay(state.level, state.lastTimestamp, nowNanos);
        List<Evidence> evidence = new ArrayList<>(state.evidence);
        return new Snapshot(key, level, state.lastConfidence, state.lastTimestamp,
                Collections.unmodifiableList(evidence));
    }

    private double decay(double value, long from, long to) {
        if (value <= 0.0D || from == Long.MIN_VALUE || to <= from) return Math.max(0.0D, value);
        long elapsed = to - from;
        if (elapsed < 0L) return Math.max(0.0D, value);
        return value * Math.pow(0.5D, (double) elapsed / halfLifeNanos);
    }

    private static final class CheckState {
        private double level;
        private int lastConfidence;
        private long lastTimestamp = Long.MIN_VALUE;
        private final ArrayDeque<Evidence> evidence = new ArrayDeque<>();
    }

    public static final class Evidence {
        public final String checkName, proof;
        public final int confidence;
        public final long severity, timestampNanos;
        public final double contribution;
        private Evidence(String checkName, int confidence, long severity, double contribution,
                String proof, long timestampNanos) {
            this.checkName = checkName; this.confidence = confidence; this.severity = severity;
            this.contribution = contribution; this.proof = proof; this.timestampNanos = timestampNanos;
        }
    }

    public static final class Snapshot {
        public final String checkName;
        public final double violationLevel;
        public final int confidence;
        public final long lastTimestampNanos;
        public final List<Evidence> evidence;
        private Snapshot(String checkName, double violationLevel, int confidence,
                long lastTimestampNanos, List<Evidence> evidence) {
            this.checkName = checkName; this.violationLevel = violationLevel;
            this.confidence = confidence; this.lastTimestampNanos = lastTimestampNanos;
            this.evidence = evidence;
        }
    }
}
