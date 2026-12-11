package com.sourcevolt.anticheatvolt.api.impl;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.impl.server.WorldReplicationHistory;

class WorldReplicationHistoryTruncationTest {

    @Test
    void doesNotInventBeforeStateAfterCapacityEvictsOlderBlockChanges() {
        WorldReplicationHistory history = new WorldReplicationHistory(16, 10_000L);
        for (int i = 0; i < 17; i++) {
            String before = i == 0 ? "AIR" : "STONE";
            String after = "STONE";
            history.recordBlock("world", 4, 64, 4, before, after,
                    "minecraft:" + before.toLowerCase(), "minecraft:stone", 100L + i);
        }

        // The first transition was evicted. Its predecessor state is no
        // longer provable, even though the second retained event has a before
        // value. Returning that value for a pre-first-event query is unsafe.
        assertNull(history.blockStateAt("world", 4, 64, 4, 99L));
        assertNull(history.blockDataAt("world", 4, 64, 4, 99L));

        // A retained transition at or before the query still provides an
        // authoritative state for the later part of the timeline.
        assertEquals("STONE", history.blockStateAt("world", 4, 64, 4, 116L));
        assertEquals("minecraft:stone", history.blockDataAt("world", 4, 64, 4, 116L));
    }


    @Test
    void evictionOfAnotherCoordinateDoesNotInvalidateKnownBeforeState() {
        WorldReplicationHistory history = new WorldReplicationHistory(16, 10_000L);
        for (int i = 0; i < 16; i++) {
            history.recordBlock("world", 100 + i, 64, 4, "AIR", "STONE",
                    "minecraft:air", "minecraft:stone", 100L + i);
        }
        history.recordBlock("world", 4, 64, 4, "DIRT", "STONE",
                "minecraft:dirt", "minecraft:stone", 116L);

        // The oldest unrelated coordinate was evicted; this coordinate's
        // first retained transition still proves its before-state.
        assertEquals("DIRT", history.blockStateAt("world", 4, 64, 4, 115L));
        assertEquals("minecraft:dirt", history.blockDataAt("world", 4, 64, 4, 115L));
    }


    @Test
    void chunkLifecycleBoundaryOnlyInvalidatesItsOwnChunkBaseline() {
        WorldReplicationHistory history = new WorldReplicationHistory(32, 10_000L);
        history.recordBlock("world", 2, 64, 2, "DIRT", "STONE", "minecraft:dirt", "minecraft:stone", 100L);
        history.recordBlock("world", 34, 64, 2, "DIRT", "STONE", "minecraft:dirt", "minecraft:stone", 101L);
        history.recordChunkBoundary("world", 0, 0, 150L);
        assertEquals("STONE", history.blockStateAt("world", 2, 64, 2, 140L));
        assertNull(history.blockStateAt("world", 2, 64, 2, 160L));
        assertNull(history.blockDataAt("world", 2, 64, 2, 160L));
        assertEquals("STONE", history.blockStateAt("world", 34, 64, 2, 160L));
        assertEquals("minecraft:stone", history.blockDataAt("world", 34, 64, 2, 160L));
        history.recordBlock("world", 2, 64, 2, "DIRT", "GOLD_BLOCK", "minecraft:dirt", "minecraft:gold_block", 200L);
        assertEquals("DIRT", history.blockStateAt("world", 2, 64, 2, 175L));
        assertEquals("minecraft:dirt", history.blockDataAt("world", 2, 64, 2, 175L));
        assertEquals("GOLD_BLOCK", history.blockStateAt("world", 2, 64, 2, 210L));
        assertEquals("minecraft:gold_block", history.blockDataAt("world", 2, 64, 2, 210L));
    }


    @Test
    void evictedChunkBoundaryOnlyInvalidatesThatChunk() {
        WorldReplicationHistory history = new WorldReplicationHistory(16, 10_000L);
        history.recordChunkBoundary("world", 0, 0, 99L);
        history.recordBlock("world", 2, 64, 2, "DIRT", "STONE", 100L);
        history.recordBlock("world", 34, 64, 2, "DIRT", "STONE", 101L);
        for (int i = 0; i < 14; i++) history.recordBlock("world", 100 + i, 64, 2, "AIR", "STONE", 102L + i);
        assertNull(history.blockStateAt("world", 2, 64, 2, 99L));
        assertEquals("STONE", history.blockStateAt("world", 2, 64, 2, 200L));
        assertEquals("STONE", history.blockStateAt("world", 34, 64, 2, 200L));
    }


    @Test
    void freshChunkBoundaryRestoresOnlyThatChunksNewBeforeState() {
        WorldReplicationHistory history = new WorldReplicationHistory(16, 10_000L);
        history.recordBlock("world", 2, 64, 2, "AIR", "STONE", 100L);
        for (int i = 0; i < 16; i++) history.recordBlock("world", 100 + i, 64, 2, "AIR", "STONE", 101L + i);
        history.recordChunkBoundary("world", 0, 0, 117L);
        history.recordBlock("world", 2, 64, 2, "DIRT", "GOLD_BLOCK", 118L);
        // A chunk-send boundary is not a complete snapshot and cannot clear
        // the ambiguity created by eviction. The later transition recovers
        // only this block from its authoritative after-state.
        assertNull(history.blockStateAt("world", 2, 64, 2, 117L));
        assertEquals("GOLD_BLOCK", history.blockStateAt("world", 2, 64, 2, 119L));
    }

    @Test
    void explicitCoverageGapPreventsInventingAnEarlierBlockState() {
        WorldReplicationHistory history = new WorldReplicationHistory(32, 10_000L);
        history.recordBlock("world", 4, 64, 4, "DIRT", "STONE",
                "minecraft:dirt", "minecraft:stone", 200L);

        history.invalidateBlockHistory(150L);

        // The gap lies between the query and the only observed transition.
        assertNull(history.blockStateAt("world", 4, 64, 4, 199L));
        assertNull(history.blockDataAt("world", 4, 64, 4, 199L));
        // The transition after the gap re-establishes this block's state.
        assertEquals("STONE", history.blockStateAt("world", 4, 64, 4, 200L));
        assertEquals("minecraft:stone", history.blockDataAt("world", 4, 64, 4, 200L));
    }

    @Test
    void freshChunkSnapshotRestoresCoverageAfterGlobalGapOverflow() {
        WorldReplicationHistory history = new WorldReplicationHistory(16, 10_000L);
        history.invalidateBlockHistory();
        history.recordBlock("world", 2, 64, 2, "DIRT", "STONE",
                "minecraft:dirt", "minecraft:stone", System.nanoTime() + 1L);
        long boundaryTime = System.nanoTime() + 2L;
        history.recordChunkBoundary("world", 0, 0, boundaryTime);
        history.recordBlock("world", 2, 64, 2, "STONE", "GOLD_BLOCK",
                "minecraft:stone", "minecraft:gold_block", boundaryTime + 1L);

        // The boundary is not a baseline: the block remains unknown until
        // its own observed post-gap transition.
        assertNull(history.blockStateAt("world", 2, 64, 2, boundaryTime));
        assertEquals("GOLD_BLOCK", history.blockStateAt("world", 2, 64, 2, boundaryTime + 2L));
        assertNull(history.blockStateAt("world", 34, 64, 2, boundaryTime + 2L));
    }

    @Test
    void chunkSnapshotDoesNotClearGlobalGapForOtherChunks() {
        WorldReplicationHistory history = new WorldReplicationHistory(16, 10_000L);
        history.invalidateBlockHistory();
        long boundaryTime = System.nanoTime() + 2L;
        history.recordChunkBoundary("world", 0, 0, boundaryTime);
        history.recordBlock("world", 2, 64, 2, "AIR", "STONE",  boundaryTime + 1L);
        history.recordBlock("world", 34, 64, 2, "DIRT", "GOLD_BLOCK", boundaryTime + 2L);

        assertEquals("STONE", history.blockStateAt("world", 2, 64, 2, boundaryTime + 3L));
        assertNull(history.blockStateAt("world", 34, 64, 2, boundaryTime + 1L));
    }

    @Test
    void chunkUnloadInvalidatesOnlyThePostUnloadViewUntilFreshChunkData() {
        WorldReplicationHistory history = new WorldReplicationHistory(32, 10_000L);
        history.recordBlock("world", 2, 64, 2, "AIR", "STONE",
                "minecraft:air", "minecraft:stone", 100L);
        history.recordBlock("world", 34, 64, 2, "AIR", "DIRT",
                "minecraft:air", "minecraft:dirt", 110L);
        history.recordChunkUnload("world", 0, 0, 200L);

        assertEquals("STONE", history.blockStateAt("world", 2, 64, 2, 150L));
        assertEquals("minecraft:stone", history.blockDataAt("world", 2, 64, 2, 150L));
        assertNull(history.blockStateAt("world", 2, 64, 2, 250L));
        assertNull(history.blockDataAt("world", 2, 64, 2, 250L));
        assertEquals("DIRT", history.blockStateAt("world", 34, 64, 2, 250L));

        history.recordChunkBoundary("world", 0, 0, 300L);
        history.recordBlock("world", 2, 64, 2, "STONE", "GOLD_BLOCK",
                "minecraft:stone", "minecraft:gold_block", 310L);
        assertEquals("GOLD_BLOCK", history.blockStateAt("world", 2, 64, 2, 320L));
        assertEquals("minecraft:gold_block", history.blockDataAt("world", 2, 64, 2, 320L));
    }


    @Test
    void chunkSendBoundaryCannotRepairGlobalCoverageGap() {
        WorldReplicationHistory history = new WorldReplicationHistory(32, 10_000L);
        history.invalidateBlockHistory(100L);
        history.recordChunkBoundary("world", 0, 0, 150L);
        assertNull(history.blockStateAt("world", 2, 64, 2, 160L));
        assertNull(history.blockDataAt("world", 2, 64, 2, 160L));
        history.recordBlock("world", 2, 64, 2, "DIRT", "STONE",
                "minecraft:dirt", "minecraft:stone", 170L);
        assertEquals("STONE", history.blockStateAt("world", 2, 64, 2, 180L));
        assertEquals("minecraft:stone", history.blockDataAt("world", 2, 64, 2, 180L));
    }

    @Test
    void laterCoverageGapInvalidatesPreviouslyObservedStateUntilNextTransition() {
        WorldReplicationHistory history = new WorldReplicationHistory(32, 10_000L);
        history.recordBlock("world", 2, 64, 2, "DIRT", "STONE",
                "minecraft:dirt", "minecraft:stone", 100L);
        history.invalidateBlockHistory(150L);
        assertEquals("STONE", history.blockStateAt("world", 2, 64, 2, 140L));
        assertNull(history.blockStateAt("world", 2, 64, 2, 160L));
        assertNull(history.blockDataAt("world", 2, 64, 2, 160L));
        history.recordBlock("world", 2, 64, 2, "GOLD_BLOCK", "DIAMOND_BLOCK",
                "minecraft:gold_block", "minecraft:diamond_block", 170L);
        assertEquals("DIAMOND_BLOCK", history.blockStateAt("world", 2, 64, 2, 180L));
        assertEquals("minecraft:diamond_block", history.blockDataAt("world", 2, 64, 2, 180L));
    }

    @Test
    void resetRestoresFirstTransitionBeforeStateAfterWorldHistoryClear() {
        WorldReplicationHistory history = new WorldReplicationHistory(16, 10_000L);
        for (int i = 0; i < 17; i++) {
            history.recordBlock("world", i, 64, 4, "AIR", "STONE", 100L + i);
        }
        history.clear();

        history.recordBlock("world", 4, 64, 4, "DIRT", "STONE", 500L);
        assertEquals("DIRT", history.blockStateAt("world", 4, 64, 4, 499L));
        assertEquals("DIRT", history.blockDataAt("world", 4, 64, 4, 499L));
    }
}