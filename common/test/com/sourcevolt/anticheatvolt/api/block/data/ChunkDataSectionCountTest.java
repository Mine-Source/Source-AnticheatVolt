package com.sourcevolt.anticheatvolt.api.block.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.block.chunks.ChunkSection;
import com.sourcevolt.anticheatvolt.api.block.palette.PaletteImpl;

class ChunkDataSectionCountTest {

    @Test
    void countsNegativeHeightOverworldSections() {
        assertEquals(24, ChunkData.sectionCount(-64, 320));
    }

    @Test
    void countsNetherAndCustomDimensionSections() {
        assertEquals(16, ChunkData.sectionCount(0, 256));
        assertEquals(32, ChunkData.sectionCount(-128, 384));
    }

    @Test
    void rejectsUnalignedOrUnboundedDimensions() {
        assertThrows(IllegalArgumentException.class, () -> ChunkData.sectionCount(-63, 320));
        assertThrows(IllegalArgumentException.class, () -> ChunkData.sectionCount(0, 0));
        assertThrows(IllegalArgumentException.class, () -> ChunkData.sectionCount(0, 4097 * 16));
    }

    @Test
    void paletteIdLookupResolvesLocalPaletteIndexesToBlockStateIds() {
        PaletteImpl palette = new PaletteImpl(ChunkSection.SIZE, 2);
        palette.addId(42);
        palette.addId(314);
        palette.setPaletteIndexAt(0, 1);
        palette.setPaletteIndexAt(1, 0);

        assertEquals(314, palette.idAt(0));
        assertEquals(42, palette.idAt(1));
    }
}
