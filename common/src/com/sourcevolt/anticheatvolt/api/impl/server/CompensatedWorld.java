package com.sourcevolt.anticheatvolt.api.impl.server;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import com.sourcevolt.anticheatvolt.api.block.Block;
import com.sourcevolt.anticheatvolt.api.block.BlockTransition;
import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.impl.server.block.CompensatedBlock;
import com.sourcevolt.anticheatvolt.api.item.ItemRegistrar;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.location.Difficulty;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.location.Vector;
import com.sourcevolt.anticheatvolt.api.location.World;
import com.sourcevolt.anticheatvolt.universal.Adapter;

/**
 * Per-player view of a world with short-lived block rollback overlays.
 *
 * <p>The overlay is deliberately bounded and concurrent because packet
 * inspection and entity-scheduler work may observe it from different threads.
 * It is not a full replicated world: unmodified blocks and entities still come
 * from the live server world.</p>
 */
public class CompensatedWorld extends World {

    private static final int MAX_TRANSITIONS = 4096;
    private static final int CLEANUP_INTERVAL = 64;

    protected final Player p;
    private final long worldSessionStartedAtNanos = System.nanoTime();
    protected volatile World serverWorld;
    private final Map<String, BlockTransition> transitions = new ConcurrentHashMap<>();
    private final AtomicInteger operationsSinceCleanup = new AtomicInteger();
    private final WorldReplicationHistory replicationHistory = new WorldReplicationHistory();
    private final ChunkSnapshotHistory chunkSnapshots = new ChunkSnapshotHistory();

    public CompensatedWorld(Player p) {
        this.p = p;
    }

    public CompensatedWorld(Player p, World w) {
        this.p = p;
        this.serverWorld = w;
    }

    public Player getPlayer() {
        return p;
    }

    /** Monotonic start of this player's current compensated-world session. */
    public long getWorldSessionStartedAtNanos() { return worldSessionStartedAtNanos; }

    /** Returns this player's bounded, latency-queryable world change journal. */
    public WorldReplicationHistory getReplicationHistory() {
        return replicationHistory;
    }

    /** Records a decoded chunk baseline delivered to this player only. */
    public void recordChunkSnapshot(com.sourcevolt.anticheatvolt.api.block.data.ChunkSnapshot snapshot, long timestampNanos) {
        chunkSnapshots.record(snapshot, timestampNanos);
    }

    /** Invalidates this player's chunk baseline after an observed world update or unload. */
    public void invalidateChunkSnapshot(int chunkX, int chunkZ, long timestampNanos) {
        chunkSnapshots.invalidate(chunkX, chunkZ, timestampNanos);
    }

    /** Invalidates all delivered chunk baselines after an uninspected outbound packet. */
    public void invalidateAllChunkSnapshots(long timestampNanos) {
        chunkSnapshots.invalidateAll(timestampNanos);
    }

    /** Replays an exact outbound protocol block-state update for this viewer. */
    public void recordBlockStateChange(int x, int y, int z, int stateId, long timestampNanos) {
        chunkSnapshots.recordStateChange(x, y, z, stateId, timestampNanos);
    }

    /** Exact protocol state ID from this player's delivered chunk view; empty means unknown. */
    public OptionalInt getBlockStateIdAtTime(int x, int y, int z, long timestampNanos) {
        return chunkSnapshots.stateIdAt(x, y, z, timestampNanos);
    }

    /** True when a viewer baseline existed or coverage was evicted/invalidated for this chunk. */
    public boolean hasChunkSnapshotCoverageOrGap(int x, int z) {
        return chunkSnapshots.hasBaselineOrCoverageGap(x, z);
    }

    public int getTrackedChunkSnapshotCount() { return chunkSnapshots.size(); }
    public long getChunkSnapshotStorageBytes() { return chunkSnapshots.storageBytes(); }

    /**
     * Returns the known block state for this player's view at a server timestamp.
     * Empty means the journal has no authoritative observation for that block.
     */
    public Optional<Block> getBlockAtAtTime(int x, int y, int z, long timestampNanos) {
        if (!replicationHistory.isWithinRetention(timestampNanos)) return Optional.empty();

        // Modern client-view snapshots are authoritative because their updates
        // are timestamped when the outbound packet is observed. Prefer them
        // over Bukkit mutation events, which may occur before the client receives
        // the corresponding block update.
        OptionalInt stateId = chunkSnapshots.stateIdAt(x, y, z, timestampNanos);
        if (stateId.isPresent()) {
            com.sourcevolt.anticheatvolt.api.packets.nms.NamedVersion registry =
                    Adapter.getAdapter().getServerVersion().getNamedVersion();
            if (registry == null || !Adapter.getAdapter().getServerVersion().getName()
                    .equals(registry.getBlockRegistryVersion())
                    || !registry.hasMaterialStateId(stateId.getAsInt())) {
                return Optional.empty();
            }
            Material material = registry.getMaterial(stateId.getAsInt());
            return material == null ? Optional.empty()
                    : Optional.of(new CompensatedBlock(new Location(this, x, y, z), material));
        }

        // Never fall back to server mutation events when a modern viewer
        // baseline existed but is currently invalid or has been evicted.
        if (chunkSnapshots.hasBaselineOrCoverageGap(x, z)) return Optional.empty();

        // Legacy block-event history remains a conservative fallback only when
        // no modern per-viewer chunk baseline or known coverage gap exists.
        String materialId = replicationHistory.blockStateAt(getName(), x, y, z, timestampNanos);
        if (materialId == null) return Optional.empty();
        Material material = ItemRegistrar.getInstance().get(materialId);
        return material == null ? Optional.empty()
                : Optional.of(new CompensatedBlock(new Location(this, x, y, z), material));
    }

    /**
     * Complete historical BlockData properties when the source can prove they
     * belong to this player's view.
     *
     * <p>Modern per-viewer chunk state IDs are decoded through the exact block
     * registry for the running server version. Unknown IDs or mismatched
     * registries remain unavailable. Do not fall back to the server-side
     * mutation journal when a modern viewer baseline exists: its before/after
     * states are not proof of what this viewer had received.</p>
     */
    public Optional<String> getBlockDataAtTime(int x, int y, int z, long timestampNanos) {
        if (!replicationHistory.isWithinRetention(timestampNanos)) return Optional.empty();

        // Exact per-viewer protocol states take precedence over server-side
        // mutation history. The active version registry reconstructs all
        // declared properties; unknown IDs remain unavailable.
        OptionalInt stateId = chunkSnapshots.stateIdAt(x, y, z, timestampNanos);
        if (stateId.isPresent()) {
            com.sourcevolt.anticheatvolt.api.packets.nms.NamedVersion registry =
                    Adapter.getAdapter().getServerVersion().getNamedVersion();
            if (registry == null || !Adapter.getAdapter().getServerVersion().getName()
                    .equals(registry.getBlockRegistryVersion())) {
                return Optional.empty();
            }
            return Optional.ofNullable(registry.getBlockData(stateId.getAsInt()));
        }

        // Do not substitute server-side BlockData when a modern viewer
        // baseline existed but is invalid, missing or has been evicted.
        if (chunkSnapshots.hasBaselineOrCoverageGap(x, z)) return Optional.empty();
        return Optional.ofNullable(replicationHistory.blockDataAt(getName(), x, y, z, timestampNanos));
    }

    /** Historical block transition for this player's view at a server timestamp. */
    public WorldReplicationHistory.BlockChange getBlockChangeAtOrBefore(int x, int y, int z,
            long timestampNanos) {
        return !replicationHistory.isWithinRetention(timestampNanos) ? null
                : replicationHistory.blockAtOrBefore(getName(), x, y, z, timestampNanos);
    }

    /** Historical entity state for this player's view at a server timestamp. */
    public WorldReplicationHistory.EntityChange getEntityChangeAtOrBefore(int entityId,
            long timestampNanos) {
        return !replicationHistory.isWithinRetention(timestampNanos) ? null
                : replicationHistory.entityAtOrBefore(getName(), entityId, timestampNanos);
    }

    protected World getServerWorld() {
        World current = serverWorld;
        if (current == null) {
            synchronized (this) {
                current = serverWorld;
                if (current == null) {
                    current = Adapter.getAdapter().getServerWorld(getPlayer());
                    serverWorld = current;
                }
            }
        }
        return current;
    }

    private static String key(int x, int y, int z) {
        return x + "_" + y + "_" + z;
    }

    private BlockTransition activeTransition(int x, int y, int z) {
        String key = key(x, y, z);
        BlockTransition transition = transitions.get(key);
        if (transition == null) {
            return null;
        }
        if (transition.expired()) {
            transitions.remove(key, transition);
            // The base World cache may contain the block from before the
            // rollback overlay expired. Force the next lookup to refresh it.
            content.remove(key);
            return null;
        }
        return transition;
    }

    @Override
    public Block getBlockAt(int x, int y, int z) {
        BlockTransition transition = activeTransition(x, y, z);
        return transition == null ? super.getBlockAt(x, y, z)
                : new CompensatedBlock(new Location(this, x, y, z), transition.getOld());
    }

    @Override
    public Block getBlockAt(double x, double y, double z) {
        return getBlockAt(toBlockCoordinate(x), toBlockCoordinate(y), toBlockCoordinate(z));
    }

    @Override
    public Block getBlockAt(Vector vector) {
        return getBlockAt(vector.getBlockX(), vector.getBlockY(), vector.getBlockZ());
    }

    @Override
    public Block getBlockAt(Location location) {
        return getBlockAt(location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    @Override
    public Block getBlockAt0(int x, int y, int z) {
        BlockTransition transition = activeTransition(x, y, z);
        if (transition != null) {
            return new CompensatedBlock(new Location(this, x, y, z), transition.getOld());
        }
        return getServerWorld().getBlockAt0(x, y, z);
    }

    /**
     * Keeps the pre-change block visible to this player for the requested
     * compensation window. Call on the owning entity scheduler before the
     * authoritative world mutation.
     *
     * @param expireTime compensation window in milliseconds; must be positive (stored using a monotonic clock)
     */
    public void addTimingBlock(long expireTime, Material next, int x, int y, int z) {
        if (expireTime <= 0 || next == null) {
            throw new IllegalArgumentException("A positive expiry and next material are required");
        }

        long now = System.nanoTime();
        long end = BlockTransition.deadlineAfterMillis(now, expireTime);
        String blockKey = key(x, y, z);
        Material currentType = getServerWorld().getBlockAt0(x, y, z).getType();

        transitions.compute(blockKey, (ignored, previous) -> {
            Material originalType = previous != null && !previous.expired()
                    ? previous.getOld() : currentType;
            long begin = previous != null && !previous.expired()
                    ? previous.getBegin() : now;
            long effectiveEnd = previous != null && !previous.expired()
                    ? Math.max(previous.getEnd(), end) : end;
            return BlockTransition.monotonic(begin, effectiveEnd, originalType, next, x, y, z);
        });

        // If this block was read before the transition was registered, the
        // normal World cache would otherwise hide the rollback overlay.
        content.remove(blockKey);
        cleanupIfNeeded();
    }

    private void cleanupIfNeeded() {
        if (operationsSinceCleanup.incrementAndGet() % CLEANUP_INTERVAL != 0
                && transitions.size() < MAX_TRANSITIONS) {
            return;
        }
        cleanupExpiredTransitions(System.nanoTime());

        // A malicious or buggy caller must not grow the overlay without bound.
        int excess = transitions.size() - MAX_TRANSITIONS;
        if (excess > 0) {
            transitions.values().stream()
                    .sorted(Comparator.comparingLong(BlockTransition::getEnd))
                    .limit(excess)
                    .forEach(transition -> {
                        String blockKey = key(transition.getX(), transition.getY(), transition.getZ());
                        if (transitions.remove(blockKey, transition)) {
                            // Eviction must invalidate the base cache as well, or
                            // a later lookup can keep a stale compensated block.
                            content.remove(blockKey);
                        }
                    });
        }
    }

    /**
     * Removes expired overlays and invalidates their cached block snapshots.
     * Package-private so expiry/cache consistency can be tested deterministically.
     */
    void cleanupExpiredTransitions(long now) {
        transitions.forEach((blockKey, transition) -> {
            if (transition.expiredAt(now) && transitions.remove(blockKey, transition)) {
                content.remove(blockKey);
            }
        });
    }

    /** Clears all temporary block history when this player changes worlds or disconnects. */
    public void clearBlockHistory() {
        transitions.clear();
        content.clear();
        replicationHistory.clear();
        chunkSnapshots.clear();
        operationsSinceCleanup.set(0);
    }

    public int getTrackedBlockTransitionCount() {
        return getTrackedBlockTransitionCount(System.nanoTime());
    }

    int getTrackedBlockTransitionCount(long now) {
        cleanupExpiredTransitions(now);
        return transitions.size();
    }

    @Override
    public List<Entity> getEntities() {
        return getServerWorld().getEntities();
    }

    @Override
    public Optional<Entity> getEntityById(int id) {
        return getServerWorld().getEntityById(id);
    }

    @Override
    public List<Entity> getNearEntity(Location loc, double distance) {
        return getServerWorld().getNearEntity(loc, distance);
    }

    @Override
    public Difficulty getDifficulty() {
        return getServerWorld().getDifficulty();
    }

    @Override
    public int getMaxHeight() {
        return getServerWorld().getMaxHeight();
    }

    @Override
    public int getMinHeight() {
        return getServerWorld().getMinHeight();
    }

    @Override
    public Object getDefault() {
        return getServerWorld().getDefault();
    }

    @Override
    public boolean isChunkLoaded(int chunkX, int chunkZ) {
        return getServerWorld().isChunkLoaded(chunkX, chunkZ);
    }

    @Override
    public String toString() {
        return "CompensatedWorld{player=" + (p == null ? null : p.getUniqueId())
                + ",name=" + getName() + ",entities=" + getEntities().size()
                + ",transitions=" + transitions.size() + "}";
    }

    @Override
    public String getName() {
        return getServerWorld().getName();
    }
}
