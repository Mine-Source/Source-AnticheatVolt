package com.sourcevolt.anticheatvolt.api.block.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ChunkSnapshotTest {

    @Test
    void preservesExactStateIdsAcrossNegativeChunkCoordinatesAndNegativeBuildHeight() {
        ChunkSnapshot snapshot = ChunkSnapshot.builder(-2, 3, -64, 320)
                .setBlockStateId(-32, -64, 48, 0)
                .setBlockStateId(-17, -1, 63, 19_842)
                .setBlockStateId(-32, 319, 48, 27_001)
                .build();

        assertEquals(0, snapshot.getBlockStateId(-32, -64, 48));
        assertEquals(19_842, snapshot.getBlockStateId(-17, -1, 63));
        assertEquals(27_001, snapshot.getBlockStateId(-32, 319, 48));
        assertEquals(24, snapshot.getSectionCount());
    }

    @Test
    void defaultsUnwrittenCellsToAirAndCompressesRepeatedStates() {
        ChunkSnapshot snapshot = ChunkSnapshot.builder(0, 0, 0, 16)
                .setBlockStateId(1, 2, 3, 7)
                .build();

        assertEquals(0, snapshot.getBlockStateId(0, 0, 0));
        assertEquals(7, snapshot.getBlockStateId(1, 2, 3));
        assertEquals(8200L, snapshot.estimatedStorageBytes());
    }

    @Test
    void rejectsCoordinatesOutsideTheSnapshotAndInvalidStateIds() {
        ChunkSnapshot.Builder builder = ChunkSnapshot.builder(0, 0, -16, 16);
        assertThrows(IllegalArgumentException.class,
                () -> builder.setBlockStateId(16, 0, 0, 1));
        assertThrows(IllegalArgumentException.class,
                () -> builder.setBlockStateId(0, 16, 0, 1));
        assertThrows(IllegalArgumentException.class,
                () -> builder.setBlockStateId(0, 0, 0, -1));

        ChunkSnapshot snapshot = builder.build();
        assertThrows(IndexOutOfBoundsException.class,
                () -> snapshot.getBlockStateId(0, 16, 0));
        assertThrows(IndexOutOfBoundsException.class,
                () -> snapshot.getBlockStateId(-1, 0, 0));
    }

    @Test
    void builderCannotBeMutatedOrConsumedTwice() {
        ChunkSnapshot.Builder builder = ChunkSnapshot.builder(1, -1, 0, 16);
        builder.build();
        assertThrows(IllegalStateException.class, builder::build);
        assertThrows(IllegalStateException.class, () -> builder.setBlockStateId(16, 0, -16, 1));
    }

    @Test
    void rejectsMisalignedAndExcessiveDimensionHeights() {
        assertThrows(IllegalArgumentException.class, () -> ChunkSnapshot.builder(0, 0, -63, 320));
        assertThrows(IllegalArgumentException.class, () -> ChunkSnapshot.builder(0, 0, 0, 4097));
    }
}
