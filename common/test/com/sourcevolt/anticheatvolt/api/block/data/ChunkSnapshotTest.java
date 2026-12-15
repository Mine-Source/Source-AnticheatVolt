package com.sourcevolt.anticheatvolt.api.block.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.block.palette.PaletteImpl;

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
        assertEquals(4104L, snapshot.estimatedStorageBytes());
    }

    @Test
    void keepsShortIndexesWhenASectionPaletteExceedsByteRange() {
        ChunkSnapshot.Builder builder = ChunkSnapshot.builder(0, 0, 0, 16);
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < 16; y++) {
                    int index = (y << 8) | (z << 4) | x;
                    builder.setBlockStateId(x, y, z, index);
                }
            }
        }

        ChunkSnapshot snapshot = builder.build();
        assertEquals(0, snapshot.getBlockStateId(0, 0, 0));
        assertEquals(255, snapshot.getBlockStateId(15, 0, 15));
        assertEquals(256, snapshot.getBlockStateId(0, 1, 0));
        assertEquals(4095, snapshot.getBlockStateId(15, 15, 15));
        assertEquals(24_576L, snapshot.estimatedStorageBytes());
    }

    @Test
    void copiesDecodedBytePaletteDirectlyIntoSnapshot() {
        PaletteImpl palette = new PaletteImpl(4096, 2);
        palette.addId(0);
        palette.addId(42);
        palette.setPaletteIndexAt(0, 1);
        palette.setPaletteIndexAt(4095, 1);

        ChunkSnapshot snapshot = ChunkSnapshot.builder(0, 0, 0, 16)
                .setSectionPalette(0, palette)
                .build();

        assertEquals(42, snapshot.getBlockStateId(0, 0, 0));
        assertEquals(0, snapshot.getBlockStateId(1, 0, 0));
        assertEquals(42, snapshot.getBlockStateId(15, 15, 15));
        assertEquals(4104L, snapshot.estimatedStorageBytes());
    }

    @Test
    void copiesDecodedShortPaletteDirectlyIntoSnapshot() {
        PaletteImpl palette = new PaletteImpl(4096, 257);
        for (int i = 0; i < 257; i++) palette.addId(1000 + i);
        palette.setPaletteIndexAt(0, 256);
        palette.setPaletteIndexAt(4095, 255);

        ChunkSnapshot snapshot = ChunkSnapshot.builder(0, 0, 0, 16)
                .setSectionPalette(0, palette)
                .build();

        assertEquals(1256, snapshot.getBlockStateId(0, 0, 0));
        assertEquals(1000, snapshot.getBlockStateId(1, 0, 0));
        assertEquals(1255, snapshot.getBlockStateId(15, 15, 15));
        assertEquals(9220L, snapshot.estimatedStorageBytes());
    }

    @Test
    void rejectsInvalidPaletteIndexesAndMixedSectionPopulation() {
        PaletteImpl invalid = new PaletteImpl(4096, 1);
        invalid.addId(0);
        invalid.setPaletteIndexAt(0, 1);
        assertThrows(IllegalArgumentException.class,
                () -> ChunkSnapshot.builder(0, 0, 0, 16).setSectionPalette(0, invalid));

        PaletteImpl valid = new PaletteImpl(4096, 1);
        valid.addId(0);
        ChunkSnapshot.Builder builder = ChunkSnapshot.builder(0, 0, 0, 16);
        builder.setBlockStateId(0, 0, 0, 1);
        assertThrows(IllegalStateException.class, () -> builder.setSectionPalette(0, valid));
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
