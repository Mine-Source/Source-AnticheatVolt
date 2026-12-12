package com.sourcevolt.anticheatvolt.api.block.data.reader;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.block.palette.PaletteType;

class ChunkSectionReader1_18Test {

    @Test
    void acceptsExactPaddedBlockAndBiomeStorageLengths() {
        assertDoesNotThrow(() -> ChunkSectionReader1_18.validatePackedArrayLength(PaletteType.BLOCKS, 4, 256));
        assertDoesNotThrow(() -> ChunkSectionReader1_18.validatePackedArrayLength(PaletteType.BIOMES, 3, 4));
    }

    @Test
    void rejectsMissingOrExtraPackedStorageInsteadOfCreatingPartialBaselines() {
        assertThrows(io.netty.handler.codec.DecoderException.class,
                () -> ChunkSectionReader1_18.validatePackedArrayLength(PaletteType.BLOCKS, 4, 255));
        assertThrows(io.netty.handler.codec.DecoderException.class,
                () -> ChunkSectionReader1_18.validatePackedArrayLength(PaletteType.BLOCKS, 4, 257));
        assertThrows(io.netty.handler.codec.DecoderException.class,
                () -> ChunkSectionReader1_18.validatePackedArrayLength(PaletteType.BIOMES, 3, 0));
    }

    @Test
    void rejectsInvalidLocalPaletteLengths() {
        assertDoesNotThrow(() -> ChunkSectionReader1_18.validatePaletteLength(PaletteType.BLOCKS, 4, 16));
        assertThrows(io.netty.handler.codec.DecoderException.class,
                () -> ChunkSectionReader1_18.validatePaletteLength(PaletteType.BLOCKS, 4, 17));
        assertThrows(io.netty.handler.codec.DecoderException.class,
                () -> ChunkSectionReader1_18.validatePaletteLength(PaletteType.BLOCKS, 4, 0));
    }
}
