package com.sourcevolt.anticheatvolt.api.impl.server;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Bounded, per-player chronological replication journal for block and entity
 * state changes. Timestamps must come from System.nanoTime(), never the client.
 */
public final class WorldReplicationHistory {
    public static final int DEFAULT_CAPACITY = 2048;
    public static final long DEFAULT_RETENTION_NANOS = 2_000_000_000L;

    private final int capacity;
    private final long retentionNanos;
    private final ArrayDeque<Change> changes;
    // Query indexes keep rewind lookups proportional to changes for the
    // requested block/chunk/entity, rather than scanning the whole journal.
    private final Map<BlockCoordinate, ArrayDeque<BlockChange>> blockChanges = new java.util.HashMap<>();
    private final Map<ChunkCoordinate, ArrayDeque<ChunkUnloadChange>> chunkUnloads = new java.util.HashMap<>();
    private final Map<ChunkCoordinate, ArrayDeque<ChunkBoundaryChange>> chunkBoundaries = new java.util.HashMap<>();
    private final Map<Integer, ArrayDeque<EntityChange>> entityChanges = new java.util.HashMap<>();
    // Retains the last known state of stationary tracked entities after their
    // movement events age out of the short rewind journal.
    private final LinkedHashMap<Integer, EntityChange> latestEntities = new LinkedHashMap<>();
    private final LinkedHashMap<Integer, EntityChange> previousEntities = new LinkedHashMap<>();
    private long latestTimestamp = Long.MIN_VALUE;
    private String world;
    // Once a block event is evicted, the journal can no longer prove the
    // before-state of the first retained event for an arbitrary older query.
    // Fail closed for that ambiguous interval rather than inventing a state.
    private long globalBlockHistoryGapAt = Long.MIN_VALUE;
    // Capacity eviction only makes the evicted coordinate ambiguous. Keep a
    // bounded set so unrelated blocks can still be rewound safely.
    private final Set<BlockCoordinate> truncatedBlockCoordinates = new LinkedHashSet<>();
    private final Set<ChunkCoordinate> truncatedChunks = new LinkedHashSet<>();
    // Out-of-order concurrent observations are not replayable. Keep the affected
    // identities fail-closed for this world session instead of returning stale state.
    private final Set<BlockCoordinate> outOfOrderBlocks = new LinkedHashSet<>();
    private final Set<ChunkCoordinate> outOfOrderChunks = new LinkedHashSet<>();
    private final Set<Integer> outOfOrderEntities = new LinkedHashSet<>();
    private boolean globalEntityHistoryGap;
    private boolean globalBlockHistoryInvalid;

    public WorldReplicationHistory() {
        this(DEFAULT_CAPACITY, DEFAULT_RETENTION_NANOS);
    }

    public WorldReplicationHistory(int capacity, long retentionNanos) {
        if (capacity < 16 || capacity > 65_536 || retentionNanos <= 0L
                || retentionNanos > 30_000_000_000L) {
            throw new IllegalArgumentException("Invalid world history bounds");
        }
        this.capacity = capacity;
        this.retentionNanos = retentionNanos;
        this.changes = new ArrayDeque<>(capacity);
    }

    public synchronized boolean recordBlock(String world, int x, int y, int z,
            String before, String after, long timestampNanos) {
        return recordBlock(world, x, y, z, before, after, before, after, timestampNanos);
    }

    /** Records both material identity and complete server BlockData properties. */
    public synchronized boolean recordBlock(String world, int x, int y, int z,
            String before, String after, String beforeState, String afterState, long timestampNanos) {
        if (world == null || world.isBlank() || before == null || after == null
                || beforeState == null || afterState == null) {
            throw new IllegalArgumentException("Invalid block replication snapshot");
        }
        return append(new BlockChange(world, x, y, z, before, after, beforeState, afterState, timestampNanos));
    }

    /**
     * Records that the client discarded a chunk. Its prior block baseline is
     * retained for rewinds before this timestamp but is unknown afterwards
     * until an observed transition for the queried block re-establishes its state.
     */
    public synchronized boolean recordChunkUnload(String world, int chunkX, int chunkZ, long timestampNanos) {
        if (world == null || world.isBlank()) throw new IllegalArgumentException("Invalid chunk unload");
        boolean recorded = append(new ChunkUnloadChange(world, chunkX, chunkZ, timestampNanos));
        return recorded;
    }

    /**
     * Records a chunk-send boundary only. This marker is not decoded block
     * data and therefore cannot establish or restore a block-state baseline.
     */
    public synchronized boolean recordChunkBoundary(String world, int chunkX, int chunkZ, long timestampNanos) {
        if (world == null || world.isBlank()) throw new IllegalArgumentException("Invalid chunk boundary");
        boolean recorded = append(new ChunkBoundaryChange(world, chunkX, chunkZ, timestampNanos));
        // This is only a chunk-send lifecycle marker, not a decoded snapshot.
        // It must never erase truncation or coverage gaps.
        return recorded;
    }

    public synchronized boolean recordEntity(int entityId, UUID uuid, String world, String type,
            double x, double y, double z, float yaw, float pitch,
            double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
            boolean removed, long timestampNanos) {
        return recordEntity(entityId, uuid, world, type, x, y, z, yaw, pitch,
                minX, minY, minZ, maxX, maxY, maxZ, 0.0D, 0.0D, 0.0D,
                false, removed, timestampNanos);
    }

    public synchronized boolean recordEntity(int entityId, UUID uuid, String world, String type,
            double x, double y, double z, float yaw, float pitch,
            double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
            double velocityX, double velocityY, double velocityZ, boolean onGround,
            boolean removed, long timestampNanos) {
        if (entityId < 0 || uuid == null || world == null || world.isBlank()
                || type == null || type.isBlank()
                || !finite(x, y, z, yaw, pitch, minX, minY, minZ, maxX, maxY, maxZ,
                        velocityX, velocityY, velocityZ)
                || minX > maxX || minY > maxY || minZ > maxZ) {
            throw new IllegalArgumentException("Invalid entity replication snapshot");
        }
        return append(new EntityChange(entityId, uuid, world, type, x, y, z, yaw, pitch,
                minX, minY, minZ, maxX, maxY, maxZ, velocityX, velocityY, velocityZ,
                onGround, removed, timestampNanos));
    }

    /** Marks one tracked entity unknown after an invalid or unobservable snapshot. */
    public synchronized void invalidateEntityHistory(int entityId) {
        if (entityId < 0) {
            globalEntityHistoryGap = true;
            return;
        }
        outOfOrderEntities.add(entityId);
        latestEntities.remove(entityId);
        previousEntities.remove(entityId);
        if (outOfOrderEntities.size() > capacity) {
            outOfOrderEntities.clear();
            globalEntityHistoryGap = true;
        }
    }

    private boolean append(Change change) {
        if (change.timestampNanos < latestTimestamp) {
            markOutOfOrder(change);
            return false;
        }
        if (world != null && !world.equals(change.world)) clear();
        world = change.world;
        latestTimestamp = change.timestampNanos;
        changes.addLast(change);
        index(change);
        if (change instanceof EntityChange) {
            EntityChange entity = (EntityChange) change;
            EntityChange previous = latestEntities.get(entity.entityId);
            if (previous != null) {
                // Refresh insertion order so frequently updated tracked entities
                // are not evicted as if they were inactive when new entities appear.
                previousEntities.remove(entity.entityId);
                previousEntities.put(entity.entityId, previous);
            }
            latestEntities.remove(entity.entityId);
            latestEntities.put(entity.entityId, entity);
            while (latestEntities.size() > capacity) {
                Integer eldest = latestEntities.keySet().iterator().next();
                latestEntities.remove(eldest);
                previousEntities.remove(eldest);
            }
            while (previousEntities.size() > capacity) {
                Integer eldest = previousEntities.keySet().iterator().next();
                previousEntities.remove(eldest);
            }
        }
        while (changes.size() > capacity) {
            removeOldestChange();
        }
        prune(change.timestampNanos);
        return true;
    }

    private void index(Change change) {
        if (change instanceof BlockChange block) {
            blockChanges.computeIfAbsent(new BlockCoordinate(block.world, block.x, block.y, block.z),
                    ignored -> new ArrayDeque<>()).addLast(block);
        } else if (change instanceof ChunkUnloadChange unload) {
            chunkUnloads.computeIfAbsent(new ChunkCoordinate(unload.world, unload.chunkX, unload.chunkZ),
                    ignored -> new ArrayDeque<>()).addLast(unload);
        } else if (change instanceof ChunkBoundaryChange boundary) {
            chunkBoundaries.computeIfAbsent(new ChunkCoordinate(boundary.world, boundary.chunkX, boundary.chunkZ),
                    ignored -> new ArrayDeque<>()).addLast(boundary);
        } else if (change instanceof EntityChange entity) {
            entityChanges.computeIfAbsent(entity.entityId, ignored -> new ArrayDeque<>()).addLast(entity);
        }
    }

    private void removeOldestChange() {
        Change change = changes.removeFirst();
        if (change instanceof BlockChange block) {
            removeIndexed(blockChanges, new BlockCoordinate(block.world, block.x, block.y, block.z), block);
        } else if (change instanceof ChunkUnloadChange unload) {
            removeIndexed(chunkUnloads, new ChunkCoordinate(unload.world, unload.chunkX, unload.chunkZ), unload);
        } else if (change instanceof ChunkBoundaryChange boundary) {
            removeIndexed(chunkBoundaries, new ChunkCoordinate(boundary.world, boundary.chunkX, boundary.chunkZ), boundary);
        } else if (change instanceof EntityChange entity) {
            removeIndexed(entityChanges, entity.entityId, entity);
        }
        markEvicted(change);
    }

    private static <K, V> void removeIndexed(Map<K, ArrayDeque<V>> index, K key, V value) {
        ArrayDeque<V> values = index.get(key);
        if (values == null) return;
        // The global journal evicts in append order, so the oldest event for
        // this key must also be the head of its per-key deque. Keep a defensive
        // fallback in case a future caller changes that invariant.
        if (values.peekFirst() == value) values.removeFirst();
        else values.removeFirstOccurrence(value);
        if (values.isEmpty()) index.remove(key);
    }

    private void prune(long nowNanos) {
        while (!changes.isEmpty()) {
            Change oldest = changes.peekFirst();
            // Subtraction is safe for normal monotonic intervals and handles a
            // negative System.nanoTime origin without assuming it is positive.
            if (nowNanos - oldest.timestampNanos <= retentionNanos) break;
            removeOldestChange();
        }
    }

    private void markOutOfOrder(Change change) {
        if (change instanceof BlockChange) {
            BlockChange block = (BlockChange) change;
            outOfOrderBlocks.add(new BlockCoordinate(block.world, block.x, block.y, block.z));
            if (outOfOrderBlocks.size() > capacity) {
                outOfOrderBlocks.clear();
                globalBlockHistoryInvalid = true;
            }
        } else if (change instanceof ChunkUnloadChange || change instanceof ChunkBoundaryChange) {
            ChunkCoordinate chunk = change instanceof ChunkUnloadChange
                    ? new ChunkCoordinate(change.world,
                            ((ChunkUnloadChange) change).chunkX, ((ChunkUnloadChange) change).chunkZ)
                    : new ChunkCoordinate(change.world,
                            ((ChunkBoundaryChange) change).chunkX, ((ChunkBoundaryChange) change).chunkZ);
            outOfOrderChunks.add(chunk);
            if (outOfOrderChunks.size() > capacity) {
                outOfOrderChunks.clear();
                globalBlockHistoryInvalid = true;
            }
        } else if (change instanceof EntityChange) {
            outOfOrderEntities.add(((EntityChange) change).entityId);
            if (outOfOrderEntities.size() > capacity) {
                outOfOrderEntities.clear();
                globalEntityHistoryGap = true;
            }
        }
    }

    private void markEvicted(Change change) {
        if (change instanceof ChunkUnloadChange) {
            ChunkUnloadChange marker = (ChunkUnloadChange) change;
            truncatedChunks.add(new ChunkCoordinate(marker.world, marker.chunkX, marker.chunkZ));
            if (truncatedChunks.size() > capacity) {
                truncatedChunks.clear();
                globalBlockHistoryInvalid = true;
            }
        }
        if (change instanceof ChunkBoundaryChange) {
            ChunkBoundaryChange marker = (ChunkBoundaryChange) change;
            truncatedChunks.add(new ChunkCoordinate(marker.world, marker.chunkX, marker.chunkZ));
            if (truncatedChunks.size() > capacity) {
                truncatedChunks.clear();
                globalBlockHistoryInvalid = true;
            }
        }
        if (change instanceof BlockChange) {
            BlockChange block = (BlockChange) change;
            truncatedBlockCoordinates.add(new BlockCoordinate(block.world, block.x, block.y, block.z));
            if (truncatedBlockCoordinates.size() > capacity) {
                // The ambiguity index is itself bounded. If it overflows,
                // conservatively invalidate all older block baselines.
                truncatedBlockCoordinates.clear();
                globalBlockHistoryInvalid = true;
            }
        }
    }

    private boolean hasTruncatedBlockHistory(String world, int x, int y, int z) {
        return truncatedBlockCoordinates.contains(new BlockCoordinate(world, x, y, z));
    }

    /**
     * A chunk-send marker is not a state snapshot. A coverage gap can only be
     * crossed by an observed transition for this exact block: its before-state
     * is not usable across the gap, while its after-state is authoritative.
     */
    private boolean crossesGlobalGap(long queryTimestamp, long sourceTimestamp) {
        return globalBlockHistoryGapAt != Long.MIN_VALUE
                && Math.min(queryTimestamp, sourceTimestamp) < globalBlockHistoryGapAt
                && Math.max(queryTimestamp, sourceTimestamp) >= globalBlockHistoryGapAt;
    }

    /** A future transition's before-state cannot bridge a gap that predates it. */
    private boolean nextStateIsAmbiguous(long queryTimestamp, long nextTimestamp) {
        return globalBlockHistoryGapAt != Long.MIN_VALUE
                && globalBlockHistoryGapAt <= nextTimestamp
                && queryTimestamp < nextTimestamp;
    }

    public synchronized BlockChange blockAtOrBefore(String world, int x, int y, int z, long timestampNanos) {
        if (world == null) return null;
        prune(timestampNanos);
        ArrayDeque<BlockChange> indexed = blockChanges.get(new BlockCoordinate(world, x, y, z));
        if (indexed == null) return null;
        Iterator<BlockChange> iterator = indexed.descendingIterator();
        while (iterator.hasNext()) {
            BlockChange block = iterator.next();
            if (block.timestampNanos <= timestampNanos) return block;
        }
        return null;
    }

    /**
     * Resolves material visible at a historical timestamp. A future transition
     * can supply its before-state only when no coverage gap lies between the
     * query and that transition. After a gap, only a later observed transition
     * for this exact block can establish a new after-state.
     */
    public synchronized String blockStateAt(String world, int x, int y, int z, long timestampNanos) {
        if (world == null) return null;
        prune(timestampNanos);
        if (globalBlockHistoryInvalid) return null;
        if (outOfOrderBlocks.contains(new BlockCoordinate(world, x, y, z))
                || outOfOrderChunks.contains(new ChunkCoordinate(world, x >> 4, z >> 4))) return null;
        long boundary = latestChunkBoundaryAtOrBefore(world, x >> 4, z >> 4, timestampNanos);
        BlockChange previous = null;
        BlockChange next = null;
        ArrayDeque<BlockChange> indexed = blockChanges.get(new BlockCoordinate(world, x, y, z));
        if (indexed != null) {
            Iterator<BlockChange> iterator = indexed.descendingIterator();
            while (iterator.hasNext()) {
                BlockChange block = iterator.next();
                if (boundary != Long.MIN_VALUE && block.timestampNanos < boundary) break;
                if (block.timestampNanos <= timestampNanos) {
                    previous = block;
                    break;
                }
                next = block;
            }
        }
        long unload = latestChunkUnloadAtOrBefore(world, x >> 4, z >> 4, timestampNanos);
        if (unload > boundary && (previous == null || previous.timestampNanos < unload)) return null;
        if (previous != null) {
            return crossesGlobalGap(timestampNanos, previous.timestampNanos)
                    ? null : previous.after;
        }
        if (hasTruncatedBlockHistory(world, x, y, z)) return null;
        if (hasTruncatedChunk(world, x >> 4, z >> 4)) return null;
        if (next == null || nextStateIsAmbiguous(timestampNanos, next.timestampNanos)
                || crossesGlobalGap(timestampNanos, next.timestampNanos)) return null;
        return next.before;
    }

    /** Returns the complete serialized BlockData visible at a historical server timestamp. */
    public synchronized String blockDataAt(String world, int x, int y, int z, long timestampNanos) {
        if (world == null) return null;
        prune(timestampNanos);
        if (globalBlockHistoryInvalid) return null;
        if (outOfOrderBlocks.contains(new BlockCoordinate(world, x, y, z))
                || outOfOrderChunks.contains(new ChunkCoordinate(world, x >> 4, z >> 4))) return null;
        long boundary = latestChunkBoundaryAtOrBefore(world, x >> 4, z >> 4, timestampNanos);
        BlockChange previous = null;
        BlockChange next = null;
        ArrayDeque<BlockChange> indexed = blockChanges.get(new BlockCoordinate(world, x, y, z));
        if (indexed != null) {
            Iterator<BlockChange> iterator = indexed.descendingIterator();
            while (iterator.hasNext()) {
                BlockChange block = iterator.next();
                if (boundary != Long.MIN_VALUE && block.timestampNanos < boundary) break;
                if (block.timestampNanos <= timestampNanos) {
                    previous = block;
                    break;
                }
                next = block;
            }
        }
        long unload = latestChunkUnloadAtOrBefore(world, x >> 4, z >> 4, timestampNanos);
        if (unload > boundary && (previous == null || previous.timestampNanos < unload)) return null;
        if (previous != null) {
            return crossesGlobalGap(timestampNanos, previous.timestampNanos)
                    ? null : previous.afterState;
        }
        if (hasTruncatedBlockHistory(world, x, y, z)) return null;
        if (hasTruncatedChunk(world, x >> 4, z >> 4)) return null;
        if (next == null || nextStateIsAmbiguous(timestampNanos, next.timestampNanos)
                || crossesGlobalGap(timestampNanos, next.timestampNanos)) return null;
        return next.beforeState;
    }

    public synchronized EntityChange entityAtOrBefore(String world, int entityId, long timestampNanos) {
        prune(timestampNanos);
        if (globalEntityHistoryGap || outOfOrderEntities.contains(entityId)) return null;
        ArrayDeque<EntityChange> indexed = entityChanges.get(entityId);
        if (indexed != null) {
            Iterator<EntityChange> iterator = indexed.descendingIterator();
            while (iterator.hasNext()) {
                EntityChange entity = iterator.next();
                if (entity.timestampNanos <= timestampNanos && entity.world.equals(world)) return entity;
            }
        }
        EntityChange baseline = latestEntities.get(entityId);
        if (baseline != null && baseline.timestampNanos <= timestampNanos && baseline.world.equals(world)) {
            return baseline;
        }
        EntityChange previous = previousEntities.get(entityId);
        return previous != null && previous.timestampNanos <= timestampNanos
                && previous.world.equals(world) ? previous : null;
    }

    private boolean hasTruncatedChunk(String world, int chunkX, int chunkZ) {
        return truncatedChunks.contains(new ChunkCoordinate(world, chunkX, chunkZ));
    }

    private long latestChunkUnloadAtOrBefore(String world, int chunkX, int chunkZ, long timestampNanos) {
        ArrayDeque<ChunkUnloadChange> indexed = chunkUnloads.get(new ChunkCoordinate(world, chunkX, chunkZ));
        if (indexed == null) return Long.MIN_VALUE;
        Iterator<ChunkUnloadChange> iterator = indexed.descendingIterator();
        while (iterator.hasNext()) {
            long timestamp = iterator.next().timestampNanos;
            if (timestamp <= timestampNanos) return timestamp;
        }
        return Long.MIN_VALUE;
    }

    private long latestChunkBoundaryAtOrBefore(String world, int chunkX, int chunkZ, long timestampNanos) {
        ArrayDeque<ChunkBoundaryChange> indexed = chunkBoundaries.get(new ChunkCoordinate(world, chunkX, chunkZ));
        if (indexed == null) return Long.MIN_VALUE;
        Iterator<ChunkBoundaryChange> iterator = indexed.descendingIterator();
        while (iterator.hasNext()) {
            long timestamp = iterator.next().timestampNanos;
            if (timestamp <= timestampNanos) return timestamp;
        }
        return Long.MIN_VALUE;
    }

    public synchronized List<Change> snapshot(long nowNanos) {
        prune(nowNanos);
        return Collections.unmodifiableList(new ArrayList<>(changes));
    }

    /**
     * Marks block history as incomplete when an upstream replication source
     * reports a truncated batch or an uncovered world update. Queries before
     * the first retained transition must then fail closed instead of treating
     * a partial journal as a complete client view.
     */
    public synchronized void invalidateBlockHistory() {
        invalidateBlockHistory(System.nanoTime());
    }

    /** Deterministic timestamp overload for ordered replication sources and tests. */
    public synchronized void invalidateBlockHistory(long timestampNanos) {
        globalBlockHistoryGapAt = Math.max(globalBlockHistoryGapAt, timestampNanos);
    }

    public synchronized void clear() {
        changes.clear();
        blockChanges.clear();
        chunkUnloads.clear();
        chunkBoundaries.clear();
        entityChanges.clear();
        latestEntities.clear();
        previousEntities.clear();
        outOfOrderBlocks.clear();
        outOfOrderChunks.clear();
        outOfOrderEntities.clear();
        globalEntityHistoryGap = false;
        globalBlockHistoryInvalid = false;
        latestTimestamp = Long.MIN_VALUE;
        world = null;
        globalBlockHistoryGapAt = Long.MIN_VALUE;
        truncatedBlockCoordinates.clear();
        truncatedChunks.clear();
    }

    /** Validates a server timestamp against this journal's bounded rewind window. */
    public boolean isWithinRetention(long timestampNanos) {
        long age = System.nanoTime() - timestampNanos;
        return age >= 0L && age <= retentionNanos;
    }

    public synchronized int size() { return changes.size(); }
    public synchronized int trackedEntityCount() { return latestEntities.size(); }
    public int capacity() { return capacity; }
    public long retentionNanos() { return retentionNanos; }

    private static boolean finite(double... values) {
        for (double value : values) if (!Double.isFinite(value)) return false;
        return true;
    }

    private static final class ChunkCoordinate {
        private final String world;
        private final int x, z;
        private ChunkCoordinate(String world, int x, int z) {
            this.world = world; this.x = x; this.z = z;
        }
        @Override public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof ChunkCoordinate)) return false;
            ChunkCoordinate that = (ChunkCoordinate) other;
            return x == that.x && z == that.z && world.equals(that.world);
        }
        @Override public int hashCode() {
            int result = world.hashCode();
            result = 31 * result + x;
            result = 31 * result + z;
            return result;
        }
    }

    private static final class BlockCoordinate {
        private final String world;
        private final int x, y, z;

        private BlockCoordinate(String world, int x, int y, int z) {
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof BlockCoordinate)) return false;
            BlockCoordinate that = (BlockCoordinate) other;
            return x == that.x && y == that.y && z == that.z && world.equals(that.world);
        }

        @Override
        public int hashCode() {
            int result = world.hashCode();
            result = 31 * result + x;
            result = 31 * result + y;
            result = 31 * result + z;
            return result;
        }
    }

    public abstract static class Change {
        public final String world;
        public final long timestampNanos;
        private Change(String world, long timestampNanos) {
            this.world = world;
            this.timestampNanos = timestampNanos;
        }
    }

    public static final class ChunkBoundaryChange extends Change {
        public final int chunkX, chunkZ;
        private ChunkBoundaryChange(String world, int chunkX, int chunkZ, long timestamp) {
            super(world, timestamp); this.chunkX = chunkX; this.chunkZ = chunkZ;
        }
    }

    public static final class ChunkUnloadChange extends Change {
        public final int chunkX, chunkZ;
        private ChunkUnloadChange(String world, int chunkX, int chunkZ, long timestamp) {
            super(world, timestamp); this.chunkX = chunkX; this.chunkZ = chunkZ;
        }
    }

    public static final class BlockChange extends Change {
        public final int x, y, z;
        public final String before, after, beforeState, afterState;
        private BlockChange(String world, int x, int y, int z, String before, String after,
                String beforeState, String afterState, long timestamp) {
            super(world, timestamp);
            this.x = x; this.y = y; this.z = z; this.before = before; this.after = after;
            this.beforeState = beforeState; this.afterState = afterState;
        }
    }

    public static final class EntityChange extends Change {
        public final int entityId;
        public final UUID uuid;
        public final String type;
        public final double x, y, z, minX, minY, minZ, maxX, maxY, maxZ;
        public final double velocityX, velocityY, velocityZ;
        public final float yaw, pitch;
        public final boolean onGround, removed;
        private EntityChange(int entityId, UUID uuid, String world, String type,
                double x, double y, double z, float yaw, float pitch,
                double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
                double velocityX, double velocityY, double velocityZ, boolean onGround,
                boolean removed, long timestamp) {
            super(world, timestamp);
            this.entityId = entityId; this.uuid = uuid; this.type = type;
            this.x = x; this.y = y; this.z = z; this.yaw = yaw; this.pitch = pitch;
            this.minX = minX; this.minY = minY; this.minZ = minZ;
            this.maxX = maxX; this.maxY = maxY; this.maxZ = maxZ;
            this.velocityX = velocityX; this.velocityY = velocityY; this.velocityZ = velocityZ;
            this.onGround = onGround; this.removed = removed;
        }

        /** Euclidean distance from a point to this retained historical hitbox. */
        public double distanceTo(double pointX, double pointY, double pointZ) {
            if (!Double.isFinite(pointX) || !Double.isFinite(pointY) || !Double.isFinite(pointZ)) {
                throw new IllegalArgumentException("Distance point must be finite");
            }
            double nearestX = Math.max(minX, Math.min(pointX, maxX));
            double nearestY = Math.max(minY, Math.min(pointY, maxY));
            double nearestZ = Math.max(minZ, Math.min(pointZ, maxZ));
            double dx = pointX - nearestX, dy = pointY - nearestY, dz = pointZ - nearestZ;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
    }
}