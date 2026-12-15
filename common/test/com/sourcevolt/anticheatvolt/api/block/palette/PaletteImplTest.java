package com.sourcevolt.anticheatvolt.api.block.palette;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

class PaletteImplTest {
    @Test
    void compactByteIndexesPreserveUnsignedValuesAndPaletteIds() {
        PaletteImpl palette = new PaletteImpl(4096, 256, true);
        for (int i = 0; i < 256; i++) palette.addId(1000 + i);
        palette.setPaletteIndexAt(0, 255);
        palette.setPaletteIndexAt(4095, 128);

        assertEquals(255, palette.paletteIndexAt(0));
        assertEquals(128, palette.paletteIndexAt(4095));
        assertEquals(1255, palette.idAt(0));
        assertEquals(1128, palette.idAt(4095));
        assertEquals(255, palette.getValues()[0]);
    }

    @Test
    void compactShortIndexesPreserveValuesAboveByteRange() {
        PaletteImpl palette = new PaletteImpl(4096, 257, true);
        for (int i = 0; i < 257; i++) palette.addId(2000 + i);
        palette.setPaletteIndexAt(0, 256);
        palette.setPaletteIndexAt(4095, 257 - 1);

        assertEquals(256, palette.paletteIndexAt(0));
        assertEquals(2256, palette.idAt(0));
        assertEquals(2256, palette.idByIndex(256));
    }

    @Test
    void regularPaletteStillResolvesGlobalIdsAndRetainsMutableValuesArray() {
        PaletteImpl palette = new PaletteImpl(4096);
        palette.setIdAt(0, 91);
        palette.setIdAt(1, 91);
        palette.setIdAt(2, 92);

        assertEquals(91, palette.idAt(1));
        assertEquals(92, palette.idAt(2));
        assertArrayEquals(new int[] {0, 0, 1}, new int[] {
                palette.paletteIndexAt(0), palette.paletteIndexAt(1), palette.paletteIndexAt(2)
        });
        palette.getValues()[3] = 1;
        assertEquals(92, palette.idAt(3));
    }
}
