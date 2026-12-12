package com.sourcevolt.anticheatvolt.api.impl.server;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.Map;
import java.util.OptionalInt;

import com.sourcevolt.anticheatvolt.api.block.data.ChunkSnapshot;

/**
 * Bounded snapshots of chunks actually delivered to one player.
 *
 * <p>Exact outbound block-state updates are replayed over the delivered
 * baseline. Unknown updates, out-of-order events, overflow and unloads create
 * a fail-closed boundary instead of returning stale state.</p>
 */
final class ChunkSnapshotHistory {
    private static final int MAX_CHUNKS = 64;
    private static final int MAX_UPDATES_PER_CHUNK = 256;
    private static final int MAX_TRUNCATED_CHUNKS = 128;
    private static final int MAX_INVALIDATED_CHUNKS = 256;
    private static final long APPROXIMATE_UPDATE_BYTES = 32L;
    private static final long MAX_BYTES = 8L * 1024L * 1024L;
    private static final long MAX_AGE_NANOS = 2_000_000_000L;

    private final LinkedHashMap<Long, Entry> snapshots = new LinkedHashMap<>(16, 0.75f, true);
    private final Set<Long> truncatedChunks = new LinkedHashSet<>();
    // Keep invalidation watermarks even when no baseline exists yet. Outbound
    // packets can be processed later on the entity scheduler than their capture
    // time; a delayed older snapshot must not resurrect an invalidated chunk.
    private final LinkedHashMap<Long, Long> invalidatedChunks = new LinkedHashMap<>();
    private long storageBytes;
    private long globalCoverageGapAt = Long.MIN_VALUE;

    synchronized void record(ChunkSnapshot snapshot, long timestampNanos) {
        if (snapshot == null) return;
        long key = key(snapshot.getChunkX(), snapshot.getChunkZ());
        Long invalidatedAt = invalidatedChunks.get(key);
        if ((invalidatedAt != null && timestampNanos <= invalidatedAt)
                || timestampNanos <= globalCoverageGapAt) return;
        Entry previous = snapshots.get(key);
        if (previous != null && timestampNanos < previous.timestampNanos) return;
        long bytes = snapshot.estimatedStorageBytes();
        if (bytes <= 0L || bytes > MAX_BYTES) {
            // A chunk-send event with an unusable decoded baseline is still a
            // coverage boundary. Keeping an older snapshot would let rewind
            // queries observe blocks the client may no longer have received.
            invalidate(snapshot.getChunkX(), snapshot.getChunkZ(), timestampNanos);
            return;
        }
        previous = snapshots.remove(key);
        if (previous != null) storageBytes -= previous.bytes + previous.updateBytes;
        truncatedChunks.remove(key);
        invalidatedChunks.remove(key);
        snapshots.put(key, new Entry(snapshot, timestampNanos, bytes));
        storageBytes += bytes;
        trim(timestampNanos);
    }

    synchronized void recordStateChange(int x, int y, int z, int stateId, long timestampNanos) {
        int chunkX = Math.floorDiv(x, 16);
        int chunkZ = Math.floorDiv(z, 16);
        Entry entry = snapshots.get(key(chunkX, chunkZ));
        if (entry == null) {
            // The update may be observed before its earlier chunk baseline is
            // processed on the entity scheduler. Fence that older baseline.
            invalidate(chunkX, chunkZ, timestampNanos);
            return;
        }
        if (timestampNanos < entry.timestampNanos) return;
        if (stateId < 0) {
            invalidate(chunkX, chunkZ, timestampNanos);
            return;
        }
        if (entry.invalidatedAt != Long.MIN_VALUE && timestampNanos >= entry.invalidatedAt) return;
        if (!entry.updates.isEmpty()
                && timestampNanos < entry.updates.get(entry.updates.size() - 1).timestampNanos) {
            invalidate(chunkX, chunkZ, timestampNanos);
            return;
        }
        if (entry.updates.size() >= MAX_UPDATES_PER_CHUNK
                || storageBytes > MAX_BYTES - APPROXIMATE_UPDATE_BYTES) {
            invalidate(chunkX, chunkZ, timestampNanos);
            return;
        }
        entry.updates.add(new StateUpdate(x, y, z, stateId, timestampNanos));
        entry.updateBytes += APPROXIMATE_UPDATE_BYTES;
        storageBytes += APPROXIMATE_UPDATE_BYTES;
    }

    synchronized void invalidate(int chunkX, int chunkZ, long timestampNanos) {
        long key = key(chunkX, chunkZ);
        Entry entry = snapshots.get(key);
        if (entry != null && timestampNanos < entry.timestampNanos) return;
        invalidatedChunks.merge(key, timestampNanos, Math::max);
        if (entry != null) invalidateEntry(entry, timestampNanos);
        if (invalidatedChunks.size() > MAX_INVALIDATED_CHUNKS) {
            // The bounded ambiguity index overflowed. Invalidate every older
            // baseline rather than forgetting which chunks had a newer boundary.
            invalidateAll(timestampNanos);
            globalCoverageGapAt = Math.max(globalCoverageGapAt, timestampNanos);
            invalidatedChunks.clear();
            truncatedChunks.clear();
        }
    }

    synchronized OptionalInt stateIdAt(int x, int y, int z, long timestampNanos) {
        int chunkX = Math.floorDiv(x, 16);
        int chunkZ = Math.floorDiv(z, 16);
        Entry entry = snapshots.get(key(chunkX, chunkZ));
        Long invalidatedAt = invalidatedChunks.get(key(chunkX, chunkZ));
        if (entry == null || timestampNanos < entry.timestampNanos
                || timestampNanos - entry.timestampNanos > MAX_AGE_NANOS
                || (globalCoverageGapAt != Long.MIN_VALUE && timestampNanos >= globalCoverageGapAt
                        && entry.timestampNanos < globalCoverageGapAt)
                || (invalidatedAt != null && timestampNanos >= invalidatedAt)
                || (entry.invalidatedAt != Long.MIN_VALUE && timestampNanos >= entry.invalidatedAt)) {
            return OptionalInt.empty();
        }
        try {
            int stateId = entry.snapshot.getBlockStateId(x, y, z);
            long latestUpdate = Long.MIN_VALUE;
            for (StateUpdate update : entry.updates) {
                if (update.x == x && update.y == y && update.z == z
                        && update.timestampNanos <= timestampNanos
                        && update.timestampNanos >= latestUpdate) {
                    stateId = update.stateId;
                    latestUpdate = update.timestampNanos;
                }
            }
            return OptionalInt.of(stateId);
        } catch (IndexOutOfBoundsException outsideDimension) {
            return OptionalInt.empty();
        }
    }

    synchronized boolean hasBaselineOrCoverageGap(int x, int z) {
        long key = key(Math.floorDiv(x, 16), Math.floorDiv(z, 16));
        return snapshots.containsKey(key) || truncatedChunks.contains(key)
                || invalidatedChunks.containsKey(key) || globalCoverageGapAt != Long.MIN_VALUE;
    }

    synchronized int size() { return snapshots.size(); }
    synchronized long storageBytes() { return storageBytes; }

    synchronized void clear() {
        snapshots.clear();
        truncatedChunks.clear();
        invalidatedChunks.clear();
        storageBytes = 0L;
        globalCoverageGapAt = Long.MIN_VALUE;
    }

    synchronized void invalidateAll(long timestampNanos) {
        for (Entry entry : snapshots.values()) {
            if (timestampNanos >= entry.timestampNanos) invalidateEntry(entry, timestampNanos);
        }
        // Also fence snapshots captured before this gap but still waiting in
        // the entity-scheduler queue, including chunks with no current entry.
        globalCoverageGapAt = Math.max(globalCoverageGapAt, timestampNanos);
    }

    private static void invalidateEntry(Entry entry, long timestampNanos) {
        if (entry.invalidatedAt == Long.MIN_VALUE || timestampNanos < entry.invalidatedAt) {
            entry.invalidatedAt = timestampNanos;
        }
    }

    private void trim(long timestampNanos) {
        Iterator<Map.Entry<Long, Entry>> iterator = snapshots.entrySet().iterator();
        while ((snapshots.size() > MAX_CHUNKS || storageBytes > MAX_BYTES) && iterator.hasNext()) {
            Map.Entry<Long, Entry> eldest = iterator.next();
            storageBytes -= eldest.getValue().bytes + eldest.getValue().updateBytes;
            truncatedChunks.add(eldest.getKey());
            iterator.remove();
            if (truncatedChunks.size() > MAX_TRUNCATED_CHUNKS) {
                truncatedChunks.clear();
                globalCoverageGapAt = Math.max(globalCoverageGapAt, timestampNanos);
            }
        }
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    private static final class Entry {
        private final ChunkSnapshot snapshot;
        private final long timestampNanos;
        private final long bytes;
        private final ArrayList<StateUpdate> updates = new ArrayList<>();
        private long updateBytes;
        private long invalidatedAt = Long.MIN_VALUE;
        private Entry(ChunkSnapshot snapshot, long timestampNanos, long bytes) {
            this.snapshot = snapshot; this.timestampNanos = timestampNanos; this.bytes = bytes;
        }
    }

    private static final class StateUpdate {
        private final int x, y, z, stateId;
        private final long timestampNanos;
        private StateUpdate(int x, int y, int z, int stateId, long timestampNanos) {
            this.x = x; this.y = y; this.z = z; this.stateId = stateId;
            this.timestampNanos = timestampNanos;
        }
    }
}
