package com.sourcevolt.anticheatvolt.api.block.chunks;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ChunkCoordinatesTest {

    @Test
    void preservesIndependentChunkXAndZCoordinates() {
        Chunk chunk = new Chunk(-12, 37);

        assertEquals(-12, chunk.getX());
        assertEquals(37, chunk.getZ());
    }
}
