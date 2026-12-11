package com.sourcevolt.anticheatvolt.api.impl.server;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalInt;

import com.sourcevolt.anticheatvolt.api.block.data.ChunkSnapshot;

/**
 * Bounded snapshots of chunks actually delivered to one player.
 *
 * <p>Any subsequent block mutation or unload invalidates that chunk baseline.
 * This intentionally sacrifices coverage instead of returning stale protocol
 * state IDs when the journal cannot yet replay every mutation exactly.</p>
 */
final class ChunkSnapshotHistory {
    private static final int MAX_CHUNKS = 64;
    private static final long MAX_BYTES = 8L * 1024L * 1024L;
    private static final long MAX_AGE_NANOS = 2_000_000_000L;

    private final LinkedHashMap<Long, Entry> snapshots = new LinkedHashMap<>(16, 0.75f, true);
    private long storageBytes;

    synchronized void record(ChunkSnapshot snapshot, long timestampNanos) {
        if (snapshot == null) return;
        long key = key(snapshot.getChunkX(), snapshot.getChunkZ());
        Entry previous = snapshots.get(key);
        if (previous != null && timestampNanos < previous.timestampNanos) return;
        previous = snapshots.remove(key);
        if (previous != null) storageBytes -= previous.bytes;
        long bytes = snapshot.estimatedStorageBytes();
        if (bytes <= 0L || bytes > MAX_BYTES) return;
        snapshots.put(key, new Entry(snapshot, timestampNanos, bytes));
        storageBytes += bytes;
        trim();
    }

    synchronized void invalidate(int chunkX, int chunkZ, long timestampNanos) {
        Entry entry = snapshots.get(key(chunkX, chunkZ));
        if (entry != null && timestampNanos >= entry.timestampNanos
                && (entry.invalidatedAt == Long.MIN_VALUE || timestampNanos < entry.invalidatedAt)) {
            entry.invalidatedAt = timestampNanos;
        }
    }

    synchronized OptionalInt stateIdAt(int x, int y, int z, long timestampNanos) {
        int chunkX = Math.floorDiv(x, 16);
        int chunkZ = Math.floorDiv(z, 16);
        Entry entry = snapshots.get(key(chunkX, chunkZ));
        if (entry == null || timestampNanos < entry.timestampNanos
                || timestampNanos - entry.timestampNanos > MAX_AGE_NANOS
                || (entry.invalidatedAt != Long.MIN_VALUE && timestampNanos >= entry.invalidatedAt)) {
            return OptionalInt.empty();
        }
        try {
            return OptionalInt.of(entry.snapshot.getBlockStateId(x, y, z));
        } catch (IndexOutOfBoundsException outsideDimension) {
            return OptionalInt.empty();
        }
    }

    synchronized int size() { return snapshots.size(); }
    synchronized long storageBytes() { return storageBytes; }

    synchronized void clear() {
        snapshots.clear();
        storageBytes = 0L;
    }

    private void trim() {
        Iterator<Map.Entry<Long, Entry>> iterator = snapshots.entrySet().iterator();
        while ((snapshots.size() > MAX_CHUNKS || storageBytes > MAX_BYTES) && iterator.hasNext()) {
            Entry eldest = iterator.next().getValue();
            storageBytes -= eldest.bytes;
            iterator.remove();
        }
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    private static final class Entry {
        private final ChunkSnapshot snapshot;
        private final long timestampNanos;
        private final long bytes;
        private long invalidatedAt = Long.MIN_VALUE;
        private Entry(ChunkSnapshot snapshot, long timestampNanos, long bytes) {
            this.snapshot = snapshot;
            this.timestampNanos = timestampNanos;
            this.bytes = bytes;
        }
    }
}
