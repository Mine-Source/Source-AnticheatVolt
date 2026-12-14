package com.sourcevolt.anticheatvolt.api.impl.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalInt;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.block.data.ChunkSnapshot;

class ChunkSnapshotHistoryTest {

    @Test
    void resolvesOnlyTheSnapshotDeliveredToThisViewerAndHonorsNegativeClockOrigins() {
        ChunkSnapshotHistory history = new ChunkSnapshotHistory();
        ChunkSnapshot snapshot = ChunkSnapshot.builder(-2, 3, -64, 320)
                .setBlockStateId(-31, -1, 49, 19_842)
                .build();

        history.record(snapshot, -500L);

        assertEquals(OptionalInt.of(19_842), history.stateIdAt(-31, -1, 49, -400L));
        assertTrue(history.stateIdAt(-31, -1, 49, -600L).isEmpty());
        assertEquals(1, history.size());
        assertTrue(history.storageBytes() > 0L);
    }

    @Test
    void invalidationPreservesQueriesBeforeTheObservedClientUpdateAndFailsClosedAfterIt() {
        ChunkSnapshotHistory history = new ChunkSnapshotHistory();
        ChunkSnapshot snapshot = ChunkSnapshot.builder(0, 0, 0, 16)
                .setBlockStateId(1, 2, 3, 42)
                .build();

        history.record(snapshot, 100L);
        history.invalidate(0, 0, 200L);

        assertEquals(OptionalInt.of(42), history.stateIdAt(1, 2, 3, 199L));
        assertTrue(history.stateIdAt(1, 2, 3, 200L).isEmpty());
    }

    @Test
    void aNewlyDeliveredSnapshotRestoresCoverageAfterAnOlderInvalidation() {
        ChunkSnapshotHistory history = new ChunkSnapshotHistory();
        history.record(ChunkSnapshot.builder(1, -1, 0, 16).build(), 100L);
        history.invalidate(1, -1, 200L);
        history.record(ChunkSnapshot.builder(1, -1, 0, 16)
                .setBlockStateId(16, 0, -16, 7).build(), 300L);

        assertEquals(OptionalInt.of(7), history.stateIdAt(16, 0, -16, 301L));
        assertTrue(history.stateIdAt(16, 0, -16, 250L).isEmpty());
    }

    @Test
    void clearReleasesAllRetainedSnapshotAccounting() {
        ChunkSnapshotHistory history = new ChunkSnapshotHistory();
        history.record(ChunkSnapshot.builder(0, 0, 0, 16).build(), 1L);
        history.clear();

        assertEquals(0, history.size());
        assertEquals(0L, history.storageBytes());
        assertTrue(history.stateIdAt(0, 0, 0, 2L).isEmpty());
    }
    @Test
    void deliveredBaselineRemainsValidUntilAnObservedInvalidationAndRejectsOutOfOrderReplacement() {
        ChunkSnapshotHistory history = new ChunkSnapshotHistory();
        history.record(ChunkSnapshot.builder(0, 0, 0, 16)
                .setBlockStateId(0, 0, 0, 5).build(), 100L);
        history.record(ChunkSnapshot.builder(0, 0, 0, 16)
                .setBlockStateId(0, 0, 0, 9).build(), 90L);

        assertEquals(OptionalInt.of(5), history.stateIdAt(0, 0, 0, 101L));
        // A quiet chunk remains the viewer's authoritative baseline even
        // after the short movement-rewind window has elapsed.
        assertEquals(OptionalInt.of(5), history.stateIdAt(0, 0, 0, 2_000_000_101L));

        history.invalidate(0, 0, 2_000_000_102L);
        assertTrue(history.stateIdAt(0, 0, 0, 2_000_000_102L).isEmpty());
    }

    @Test
    void replaysExactBlockStateUpdatesOnlyAtOrAfterTheirServerTimestamp() {
        ChunkSnapshotHistory history = new ChunkSnapshotHistory();
        history.record(ChunkSnapshot.builder(0, 0, 0, 16)
                .setBlockStateId(1, 2, 3, 4).build(), 100L);
        long baselineBytes = history.storageBytes();
        history.recordStateChange(1, 2, 3, 77, 200L);

        assertEquals(baselineBytes + 128L, history.storageBytes());
        assertEquals(OptionalInt.of(4), history.stateIdAt(1, 2, 3, 199L));
        assertEquals(OptionalInt.of(77), history.stateIdAt(1, 2, 3, 200L));
        assertEquals(OptionalInt.of(0), history.stateIdAt(2, 2, 3, 200L));
    }

    @Test
    void outOfOrderStateUpdatesInvalidateTheBaselineFromTheAmbiguousTimestamp() {
        ChunkSnapshotHistory history = new ChunkSnapshotHistory();
        history.record(ChunkSnapshot.builder(0, 0, 0, 16).build(), 100L);
        history.recordStateChange(1, 1, 1, 10, 300L);
        history.recordStateChange(2, 1, 1, 20, 250L);

        assertTrue(history.stateIdAt(1, 1, 1, 250L).isEmpty());
        assertTrue(history.stateIdAt(1, 1, 1, 300L).isEmpty());
    }

    @Test
    void updateOverflowFailsClosedInsteadOfReturningAnIncompleteReplay() {
        ChunkSnapshotHistory history = new ChunkSnapshotHistory();
        history.record(ChunkSnapshot.builder(0, 0, 0, 16).build(), 1L);
        for (int i = 0; i < 1_025; i++) {
            history.recordStateChange(i % 16, 0, (i / 16) % 16, i + 1, i + 2L);
        }

        assertTrue(history.stateIdAt(0, 0, 0, 2_000L).isEmpty());
    }

    @Test
    void retainsMoreThanFiveHundredUpdatesInAnActiveChunkBeforeFailingClosed() {
        ChunkSnapshotHistory history = new ChunkSnapshotHistory();
        history.record(ChunkSnapshot.builder(0, 0, 0, 16)
                .setBlockStateId(0, 0, 0, 5).build(), 1L);
        for (int i = 1; i <= 600; i++) {
            int x = i % 16;
            int z = (i / 16) % 16;
            history.recordStateChange(x, 0, z, i + 5, i + 1L);
        }

        assertEquals(OptionalInt.of(605), history.stateIdAt(8, 0, 5, 700L));
        assertTrue(history.storageBytes() < 8L * 1024L * 1024L);
    }

    @Test
    void inspectionGapInvalidatesEveryViewerBaselineAtItsTimestamp() {
        ChunkSnapshotHistory history = new ChunkSnapshotHistory();
        history.record(ChunkSnapshot.builder(0, 0, 0, 16)
                .setBlockStateId(0, 0, 0, 5).build(), 100L);
        history.record(ChunkSnapshot.builder(2, 0, 0, 16)
                .setBlockStateId(32, 0, 0, 9).build(), 100L);

        history.invalidateAll(200L);

        assertEquals(OptionalInt.of(5), history.stateIdAt(0, 0, 0, 199L));
        assertTrue(history.stateIdAt(0, 0, 0, 200L).isEmpty());
        assertTrue(history.stateIdAt(32, 0, 0, 200L).isEmpty());
    }

    @Test
    void evictedBaselinesLeaveAChunkCoverageGapUntilThatChunkIsResnapshotted() {
        ChunkSnapshotHistory history = new ChunkSnapshotHistory();
        history.record(ChunkSnapshot.builder(0, 0, 0, 16).build(), 1L);
        for (int chunkX = 1; chunkX <= 512; chunkX++) {
            history.record(ChunkSnapshot.builder(chunkX, 0, 0, 16).build(), chunkX + 1L);
        }

        assertTrue(history.hasBaselineOrCoverageGap(0, 0));
        assertTrue(history.stateIdAt(0, 0, 0, 100L).isEmpty());

        history.record(ChunkSnapshot.builder(0, 0, 0, 16)
                .setBlockStateId(0, 0, 0, 13).build(), 100L);
        assertEquals(OptionalInt.of(13), history.stateIdAt(0, 0, 0, 101L));
    }

    @Test
    void delayedOlderSnapshotCannotResurrectAChunkAfterItsInvalidation() {
        ChunkSnapshotHistory history = new ChunkSnapshotHistory();
        history.invalidate(5, -3, 200L);
        history.record(ChunkSnapshot.builder(5, -3, 0, 16)
                .setBlockStateId(80, 0, -48, 11).build(), 100L);

        assertTrue(history.stateIdAt(80, 0, -48, 250L).isEmpty());
        assertTrue(history.hasBaselineOrCoverageGap(80, -48));

        history.record(ChunkSnapshot.builder(5, -3, 0, 16)
                .setBlockStateId(80, 0, -48, 17).build(), 300L);
        assertEquals(OptionalInt.of(17), history.stateIdAt(80, 0, -48, 301L));
    }

    @Test
    void olderInvalidationCannotInvalidateANewerDeliveredSnapshot() {
        ChunkSnapshotHistory history = new ChunkSnapshotHistory();
        history.record(ChunkSnapshot.builder(2, 4, 0, 16)
                .setBlockStateId(32, 0, 64, 23).build(), 300L);
        history.invalidate(2, 4, 200L);

        assertEquals(OptionalInt.of(23), history.stateIdAt(32, 0, 64, 301L));
    }

    @Test
    void globalInspectionGapRejectsDelayedSnapshotsCapturedBeforeTheGap() {
        ChunkSnapshotHistory history = new ChunkSnapshotHistory();
        history.invalidateAll(200L);
        history.record(ChunkSnapshot.builder(3, 2, 0, 16)
                .setBlockStateId(48, 0, 32, 6).build(), 100L);

        assertTrue(history.stateIdAt(48, 0, 32, 250L).isEmpty());

        history.record(ChunkSnapshot.builder(3, 2, 0, 16)
                .setBlockStateId(48, 0, 32, 12).build(), 300L);
        assertEquals(OptionalInt.of(12), history.stateIdAt(48, 0, 32, 301L));
    }

    @Test
    void outOfOrderUpdateWatermarkSurvivesEvictionOfItsBaseline() {
        ChunkSnapshotHistory history = new ChunkSnapshotHistory();
        history.record(ChunkSnapshot.builder(0, 0, 0, 16).build(), 100L);
        history.recordStateChange(0, 0, 0, 10, 300L);
        history.recordStateChange(0, 0, 0, 11, 250L);
        for (int chunkX = 1; chunkX <= 512; chunkX++) {
            history.record(ChunkSnapshot.builder(chunkX, 0, 0, 16).build(), 400L + chunkX);
        }

        history.record(ChunkSnapshot.builder(0, 0, 0, 16)
                .setBlockStateId(0, 0, 0, 99).build(), 200L);
        assertTrue(history.stateIdAt(0, 0, 0, 500L).isEmpty());
    }

    @Test
    void blockUpdateWithoutBaselineFencesAnOlderDelayedChunkSnapshot() {
        ChunkSnapshotHistory history = new ChunkSnapshotHistory();
        history.recordStateChange(4, 0, 4, 31, 200L);
        history.record(ChunkSnapshot.builder(0, 0, 0, 16)
                .setBlockStateId(4, 0, 4, 7).build(), 100L);

        assertTrue(history.stateIdAt(4, 0, 4, 250L).isEmpty());

        history.record(ChunkSnapshot.builder(0, 0, 0, 16)
                .setBlockStateId(4, 0, 4, 12).build(), 300L);
        assertEquals(OptionalInt.of(12), history.stateIdAt(4, 0, 4, 301L));
    }


    @Test
    void retainsNormalViewerRadiusInsteadOfEvictingSpawnChunksAfterSixtyFourSends() {
        ChunkSnapshotHistory history = new ChunkSnapshotHistory();
        history.record(ChunkSnapshot.builder(0, 0, 0, 16)
                .setBlockStateId(1, 1, 1, 73).build(), 1L);
        for (int chunkX = 1; chunkX <= 242; chunkX++) {
            history.record(ChunkSnapshot.builder(chunkX, 0, 0, 16)
                    .setBlockStateId(chunkX * 16, 0, 0, chunkX).build(), chunkX + 1L);
        }

        assertEquals(243, history.size());
        assertEquals(OptionalInt.of(73), history.stateIdAt(1, 1, 1, 300L));
    }

    @Test
    void concurrentViewerSnapshotUpdatesRemainBoundedAndConsistent() throws Exception {
        ChunkSnapshotHistory history = new ChunkSnapshotHistory();
        ExecutorService pool = Executors.newFixedThreadPool(4);
        CountDownLatch start = new CountDownLatch(1);
        Future<?>[] writers = new Future<?>[4];

        for (int worker = 0; worker < writers.length; worker++) {
            final int chunkX = worker;
            writers[worker] = pool.submit(() -> {
                try {
                    start.await();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(interrupted);
                }
                int x = chunkX * 16;
                history.record(ChunkSnapshot.builder(chunkX, 0, 0, 16)
                        .setBlockStateId(x, 0, 0, 1).build(), 100L);
                for (int i = 1; i <= 300; i++) {
                    long timestamp = 100L + i;
                    history.recordStateChange(x, 0, 0, i + 1, timestamp);
                    history.stateIdAt(x, 0, 0, timestamp);
                }
            });
        }

        start.countDown();
        try {
            for (Future<?> writer : writers) writer.get();
        } finally {
            pool.shutdownNow();
        }

        assertTrue(history.size() <= 512);
        assertTrue(history.storageBytes() <= 8L * 1024L * 1024L);
    }


    @Test
    void indexesUpdatesPerCoordinateAndUsesTheLatestStateAtOrBeforeTheQueryTime() {
        ChunkSnapshotHistory history = new ChunkSnapshotHistory();
        history.record(ChunkSnapshot.builder(0, 0, 0, 16)
                .setBlockStateId(1, 2, 3, 4).build(), 100L);

        history.recordStateChange(1, 2, 3, 77, 200L);
        history.recordStateChange(2, 2, 3, 88, 250L);
        history.recordStateChange(1, 2, 3, 99, 300L);

        assertEquals(OptionalInt.of(4), history.stateIdAt(1, 2, 3, 199L));
        assertEquals(OptionalInt.of(77), history.stateIdAt(1, 2, 3, 200L));
        assertEquals(OptionalInt.of(77), history.stateIdAt(1, 2, 3, 299L));
        assertEquals(OptionalInt.of(99), history.stateIdAt(1, 2, 3, 300L));
        assertEquals(OptionalInt.of(0), history.stateIdAt(2, 2, 3, 249L));
        assertEquals(OptionalInt.of(88), history.stateIdAt(2, 2, 3, 250L));
    }


}
