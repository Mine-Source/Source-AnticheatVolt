package com.sourcevolt.anticheatvolt.api.impl;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.impl.server.WorldReplicationHistory;

class WorldReplicationHistoryTest {

    @Test
    void recordsAndRewindsBlockChangesUsingServerTime() {
        WorldReplicationHistory history = new WorldReplicationHistory(32, 1_000L);
        assertTrue(history.recordBlock("world", 4, 70, -3, "STONE", "AIR", -500L));
        assertTrue(history.recordBlock("world", 4, 70, -3, "AIR", "WATER", -250L));

        WorldReplicationHistory.BlockChange beforeSecondChange =
                history.blockAtOrBefore("world", 4, 70, -3, -300L);
        assertNotNull(beforeSecondChange);
        assertEquals("STONE", beforeSecondChange.before);
        assertEquals("AIR", beforeSecondChange.after);

        WorldReplicationHistory.BlockChange latest =
                history.blockAtOrBefore("world", 4, 70, -3, -200L);
        assertEquals("WATER", latest.after);
        assertEquals("STONE", history.blockStateAt("world", 4, 70, -3, -600L));
        assertEquals("AIR", history.blockStateAt("world", 4, 70, -3, -300L));
        assertEquals("WATER", history.blockStateAt("world", 4, 70, -3, -200L));
        assertNull(history.blockStateAt("world", 99, 70, 99, -200L));
    }

    @Test
    void rewindsCompleteBlockDataProperties() {
        WorldReplicationHistory history = new WorldReplicationHistory(32, 1_000L);
        history.recordBlock("world", 1, 64, 1, "OAK_STAIRS", "AIR",
                "minecraft:oak_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]",
                "minecraft:air", 100L);
        history.recordBlock("world", 1, 64, 1, "AIR", "OAK_STAIRS",
                "minecraft:air", "minecraft:oak_stairs[facing=west,half=top,shape=inner_left,waterlogged=true]", 200L);

        assertEquals("minecraft:oak_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]",
                history.blockDataAt("world", 1, 64, 1, 50L));
        assertEquals("minecraft:air", history.blockDataAt("world", 1, 64, 1, 150L));
        assertEquals("minecraft:oak_stairs[facing=west,half=top,shape=inner_left,waterlogged=true]",
                history.blockDataAt("world", 1, 64, 1, 250L));
    }

    @Test
    void resolvesMultipleChangesAtTheSameTimestampInInsertionOrder() {
        WorldReplicationHistory history = new WorldReplicationHistory(32, 1_000L);
        history.recordBlock("world", 2, 64, 3, "STONE", "AIR",
                "minecraft:stone", "minecraft:air", 100L);
        history.recordBlock("world", 2, 64, 3, "AIR", "WATER",
                "minecraft:air", "minecraft:water[level=0]", 100L);

        assertEquals("STONE", history.blockStateAt("world", 2, 64, 3, 99L));
        assertEquals("WATER", history.blockStateAt("world", 2, 64, 3, 100L));
        assertEquals("minecraft:stone", history.blockDataAt("world", 2, 64, 3, 99L));
        assertEquals("minecraft:water[level=0]", history.blockDataAt("world", 2, 64, 3, 100L));
    }

    @Test
    void rejectsOutOfOrderSnapshotsAndBoundsCapacity() {
        WorldReplicationHistory history = new WorldReplicationHistory(16, 10_000L);
        assertTrue(history.recordBlock("world", 0, 0, 0, "AIR", "STONE", 10L));
        assertFalse(history.recordBlock("world", 1, 0, 0, "AIR", "DIRT", 9L));
        for (int i = 1; i <= 20; i++) {
            assertTrue(history.recordBlock("world", i, 0, 0, "AIR", "STONE", 10L + i));
        }
        assertEquals(16, history.size());
        assertNull(history.blockAtOrBefore("world", 0, 0, 0, 100L));
    }

    @Test
    void clearsWhenWorldChangesAndExpiresOldEntries() {
        WorldReplicationHistory history = new WorldReplicationHistory(32, 100L);
        history.recordBlock("world-a", 0, 0, 0, "STONE", "AIR", 100L);
        history.recordBlock("world-b", 0, 0, 0, "AIR", "DIRT", 150L);
        assertFalse(history.recordBlock("world-a", 1, 0, 0, "AIR", "STONE", 140L));
        assertEquals(1, history.size());
        assertNull(history.blockAtOrBefore("world-a", 0, 0, 0, 150L));
        assertEquals("DIRT", history.blockAtOrBefore("world-b", 0, 0, 0, 150L).after);
        assertTrue(history.snapshot(300L).isEmpty());
    }

    @Test
    void storesEntityLifecycleAndRejectsInvalidBounds() {
        WorldReplicationHistory history = new WorldReplicationHistory(32, 1_000L);
        UUID id = UUID.randomUUID();
        assertTrue(history.recordEntity(7, id, "world", "ZOMBIE",
                1, 2, 3, 90, 0, 0.7, 2, 2.7, 1.3, 3.9, 3.3,
                false, 20L));
        WorldReplicationHistory.EntityChange snapshot = history.entityAtOrBefore("world", 7, 20L);
        assertNotNull(snapshot);
        assertEquals(id, snapshot.uuid);
        assertEquals("ZOMBIE", snapshot.type);
        assertFalse(snapshot.removed);

        assertTrue(history.recordEntity(7, id, "world", "ZOMBIE",
                1, 2, 3, 90, 0, 0.7, 2, 2.7, 1.3, 3.9, 3.3,
                true, 21L));
        assertTrue(history.entityAtOrBefore("world", 7, 21L).removed);
        assertThrows(IllegalArgumentException.class, () -> history.recordEntity(8, id, "world", "ZOMBIE",
                1, 2, 3, 0, 0, 4, 2, 2, 1, 3, 3, false, 22L));
    }
    @Test
    void invalidEntitySnapshotCannotReuseTheLastKnownHitbox() {
        WorldReplicationHistory history = new WorldReplicationHistory(32, 1_000L);
        UUID id = UUID.randomUUID();
        history.recordEntity(7, id, "world", "ZOMBIE",
                1, 2, 3, 90, 0, 0.7, 2, 2.7, 1.3, 3.9, 3.3,
                false, 20L);

        assertNotNull(history.entityAtOrBefore("world", 7, 20L));
        history.invalidateEntityHistory(7);

        assertNull(history.entityAtOrBefore("world", 7, 21L));
    }

    @Test
    void remainsBoundedUnderLargeChangeBursts() {
        WorldReplicationHistory history = new WorldReplicationHistory(2_048, 2_000_000_000L);
        for (int i = 0; i < 100_000; i++) {
            history.recordBlock("world", i, 64, 0, "AIR", "STONE", i);
        }
        assertEquals(2_048, history.size());
        assertEquals(2_048, history.snapshot(100_000L).size());
    }

    @Test
    void capturesEntityVelocityAndGroundState() {
        WorldReplicationHistory history = new WorldReplicationHistory(32, 1_000L);
        UUID id = UUID.randomUUID();
        history.recordEntity(12, id, "world", "PLAYER",
                1, 64, 2, 45, 0, 0.7, 64, 1.7, 1.3, 65.8, 2.3,
                0.25, -0.08, 0.5, true, false, 50L);
        WorldReplicationHistory.EntityChange snapshot = history.entityAtOrBefore("world", 12, 50L);
        assertNotNull(snapshot);
        assertEquals(0.25D, snapshot.velocityX, 0.0D);
        assertEquals(-0.08D, snapshot.velocityY, 0.0D);
        assertEquals(0.5D, snapshot.velocityZ, 0.0D);
        assertTrue(snapshot.onGround);
    }

    @Test
    void retainsLastKnownStationaryEntityBaselineAfterJournalExpiry() {
        WorldReplicationHistory history = new WorldReplicationHistory(16, 100L);
        UUID id = UUID.randomUUID();
        history.recordEntity(9, id, "world", "PLAYER",
                4, 65, 4, 0, 0, 3.7, 65, 3.7, 4.3, 66.8, 4.3,
                false, 10L);

        assertTrue(history.snapshot(500L).isEmpty());
        WorldReplicationHistory.EntityChange baseline = history.entityAtOrBefore("world", 9, 500L);
        assertNotNull(baseline);
        assertEquals(10L, baseline.timestampNanos);
        assertFalse(baseline.removed);

        history.recordEntity(9, id, "world", "PLAYER",
                5, 65, 4, 0, 0, 4.7, 65, 3.7, 5.3, 66.8, 4.3,
                false, 600L);
        assertEquals(4.0D, history.entityAtOrBefore("world", 9, 500L).x, 1.0E-9D);
        assertEquals(5.0D, history.entityAtOrBefore("world", 9, 700L).x, 1.0E-9D);
    }

    @Test
    void boundsStationaryEntityBaselinesAndClearsThemOnWorldChange() {
        WorldReplicationHistory history = new WorldReplicationHistory(16, 1_000L);
        for (int i = 0; i < 20; i++) {
            history.recordEntity(i, UUID.randomUUID(), "world-a", "ZOMBIE",
                    i, 64, 0, 0, 0, i - 0.3, 64, -0.3, i + 0.3, 65.8, 0.3,
                    false, 100L + i);
        }
        assertNull(history.entityAtOrBefore("world-a", 0, 200L));
        assertNotNull(history.entityAtOrBefore("world-a", 19, 200L));

        history.recordBlock("world-b", 0, 0, 0, "AIR", "STONE", 200L);
        assertNull(history.entityAtOrBefore("world-a", 19, 200L));
        assertTrue(history.snapshot(200L).size() == 1);
    }

    @Test
    void frequentlyUpdatedEntityBaselineSurvivesNewEntityChurn() {
        WorldReplicationHistory history = new WorldReplicationHistory(16, 10L);
        UUID active = UUID.randomUUID();
        history.recordEntity(0, active, "world", "PLAYER",
                0, 64, 0, 0, 0, -0.3, 64, -0.3, 0.3, 65.8, 0.3,
                false, 1L);
        for (int i = 1; i < 16; i++) {
            history.recordEntity(i, UUID.randomUUID(), "world", "ZOMBIE",
                    i, 64, 0, 0, 0, i - 0.3, 64, -0.3, i + 0.3, 65.8, 0.3,
                    false, 1L + i);
        }
        history.recordEntity(0, active, "world", "PLAYER",
                2, 64, 0, 0, 0, 1.7, 64, -0.3, 2.3, 65.8, 0.3,
                false, 20L);
        history.recordEntity(16, UUID.randomUUID(), "world", "ZOMBIE",
                16, 64, 0, 0, 0, 15.7, 64, -0.3, 16.3, 65.8, 0.3,
                false, 21L);

        WorldReplicationHistory.EntityChange retained = history.entityAtOrBefore("world", 0, 1_000L);
        assertNotNull(retained);
        assertEquals(2.0D, retained.x, 0.0D);
        assertEquals(16, history.trackedEntityCount());
    }

    @Test
    void concurrentReadersAndWriterKeepJournalConsistentAndBounded() throws Exception {
        WorldReplicationHistory history = new WorldReplicationHistory(128, 2_000_000_000L);
        ExecutorService pool = Executors.newFixedThreadPool(5);
        CountDownLatch start = new CountDownLatch(1);
        Future<?> writer = pool.submit(() -> {
            await(start);
            for (int i = 1; i <= 20_000; i++) {
                history.recordBlock("world", i % 64, 64, i % 64,
                        "AIR", "STONE", i);
            }
        });
        Future<?>[] readers = new Future<?>[4];
        for (int thread = 0; thread < readers.length; thread++) {
            readers[thread] = pool.submit(() -> {
                await(start);
                for (int i = 0; i < 2_000; i++) {
                    history.snapshot(20_000L);
                    history.blockStateAt("world", i % 64, 64, i % 64, 20_000L);
                    history.size();
                }
            });
        }
        start.countDown();
        writer.get();
        for (Future<?> reader : readers) reader.get();
        pool.shutdownNow();
        assertTrue(history.size() <= history.capacity());
    }

    @Test
    void indexedRewindQueriesReturnUnknownForNullWorld() {
        WorldReplicationHistory history = new WorldReplicationHistory(32, 1_000L);
        assertNull(history.blockAtOrBefore(null, 1, 64, 1, 100L));
        assertNull(history.blockStateAt(null, 1, 64, 1, 100L));
        assertNull(history.blockDataAt(null, 1, 64, 1, 100L));
    }


    @Test
    void indexedRewindLookupsStayCorrectAcrossUnrelatedEventsAndEviction() {
        WorldReplicationHistory history = new WorldReplicationHistory(2_048, 2_000_000_000L);
        history.recordChunkBoundary("world", 0, 0, 1L);
        history.recordBlock("world", 1, 64, 1, "STONE", "AIR",
                "minecraft:stone", "minecraft:air", 2L);

        for (int i = 0; i < 1_500; i++) {
            history.recordBlock("world", 100 + i, 64, 100 + i,
                    "AIR", "DIRT", "minecraft:air", "minecraft:dirt", 3L + i);
        }

        history.recordBlock("world", 1, 64, 1, "AIR", "WATER",
                "minecraft:air", "minecraft:water[level=0]", 2_000L);
        assertEquals("WATER", history.blockStateAt("world", 1, 64, 1, 2_000L));
        assertEquals("minecraft:air", history.blockDataAt("world", 1, 64, 1, 1_999L));
        assertEquals("minecraft:water[level=0]", history.blockDataAt("world", 1, 64, 1, 2_000L));

        // Push beyond journal capacity. The original transition must be evicted
        // from both the global journal and its coordinate index, while the
        // newer target transition remains queryable after unrelated evictions.
        for (int i = 0; i < 700; i++) {
            history.recordBlock("world", 1, 64, 1, "WATER", "STONE",
                    "minecraft:water[level=0]", "minecraft:stone", 2_001L + i);
        }
        assertNull(history.blockStateAt("world", 1, 64, 1, 1_999L));
        assertEquals("STONE", history.blockStateAt("world", 1, 64, 1, 2_700L));

        history.recordChunkUnload("world", 0, 0, 2_701L);
        assertNull(history.blockStateAt("world", 1, 64, 1, 2_702L));
        assertEquals("STONE", history.blockStateAt("world", 1, 64, 1, 2_700L));
    }


    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new AssertionError(interrupted);
        }
    }

    @Test
    void computesDistanceToHistoricalEntityHitbox() {
        WorldReplicationHistory history = new WorldReplicationHistory(32, 1_000L);
        UUID id = UUID.randomUUID();
        history.recordEntity(4, id, "world", "PLAYER",
                0.5, 1, 0.5, 0, 0, 0, 0, 0, 1, 2, 1,
                false, 10L);
        WorldReplicationHistory.EntityChange hitbox = history.entityAtOrBefore("world", 4, 10L);
        assertEquals(0.0D, hitbox.distanceTo(0.5D, 1.0D, 0.5D), 1.0E-9D);
        assertEquals(1.0D, hitbox.distanceTo(2.0D, 1.0D, 0.5D), 1.0E-9D);
        assertThrows(IllegalArgumentException.class, () -> hitbox.distanceTo(Double.NaN, 0, 0));
    }

    @Test
    void outOfOrderBlockObservationInvalidatesOnlyItsCoordinate() {
        WorldReplicationHistory history = new WorldReplicationHistory(32, 1_000L);
        assertTrue(history.recordBlock("world", 1, 64, 1, "AIR", "STONE", 10L));
        assertTrue(history.recordBlock("world", 2, 64, 2, "AIR", "DIRT", 20L));
        assertFalse(history.recordBlock("world", 1, 64, 1, "STONE", "GOLD_BLOCK", 15L));

        assertNull(history.blockStateAt("world", 1, 64, 1, 30L));
        assertEquals("DIRT", history.blockStateAt("world", 2, 64, 2, 30L));
    }

    @Test
    void outOfOrderEntityObservationInvalidatesThatEntityInsteadOfReturningStalePose() {
        WorldReplicationHistory history = new WorldReplicationHistory(32, 1_000L);
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        assertTrue(history.recordEntity(7, first, "world", "PLAYER",
                1, 64, 1, 0, 0, 0.7, 64, 0.7, 1.3, 65.8, 1.3,
                false, 10L));
        assertTrue(history.recordEntity(8, second, "world", "ZOMBIE",
                2, 64, 2, 0, 0, 1.7, 64, 1.7, 2.3, 65.8, 2.3,
                false, 20L));
        assertFalse(history.recordEntity(7, first, "world", "PLAYER",
                3, 64, 1, 0, 0, 2.7, 64, 0.7, 3.3, 65.8, 1.3,
                false, 15L));

        assertNull(history.entityAtOrBefore("world", 7, 30L));
        assertNotNull(history.entityAtOrBefore("world", 8, 30L));
    }

    @Test
    void outOfOrderChunkLifecycleInvalidatesOnlyItsChunk() {
        WorldReplicationHistory history = new WorldReplicationHistory(32, 1_000L);
        assertTrue(history.recordChunkBoundary("world", 0, 0, 10L));
        assertTrue(history.recordBlock("world", 2, 64, 2, "AIR", "STONE", 11L));
        assertTrue(history.recordBlock("world", 34, 64, 2, "AIR", "DIRT", 20L));
        assertFalse(history.recordChunkUnload("world", 0, 0, 15L));

        assertNull(history.blockStateAt("world", 2, 64, 2, 30L));
        assertEquals("DIRT", history.blockStateAt("world", 34, 64, 2, 30L));
    }

}
