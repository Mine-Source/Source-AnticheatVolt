package com.sourcevolt.anticheatvolt.common.protocols.checkprocessor;

/** Requires suspicious RTT samples to arrive within a bounded monotonic-time window. */
final class PingSpoofSampleWindow {
    private final long windowNanos;
    private int count;
    private long lastSampleNanos = Long.MIN_VALUE;

    PingSpoofSampleWindow(long windowNanos) {
        if (windowNanos <= 0L) throw new IllegalArgumentException("Window must be positive");
        this.windowNanos = windowNanos;
    }

    int record(long timestampNanos) {
        if (lastSampleNanos != Long.MIN_VALUE
                && (timestampNanos < lastSampleNanos
                    || timestampNanos - lastSampleNanos > windowNanos)) {
            count = 0;
        }
        lastSampleNanos = timestampNanos;
        return ++count;
    }

    void reset() {
        count = 0;
        lastSampleNanos = Long.MIN_VALUE;
    }

    int count() {
        return count;
    }
}
