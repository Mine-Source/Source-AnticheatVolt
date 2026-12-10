package com.sourcevolt.anticheatvolt.api.location;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class WorldCoordinateTest {

    @Test
    void convertsNegativeFractionalCoordinatesUsingFloor() {
        assertEquals(-1, World.toBlockCoordinate(-0.25D));
        assertEquals(-2, World.toBlockCoordinate(-1.25D));
    }

    @Test
    void keepsPositiveFractionalCoordinatesInTheirContainingBlock() {
        assertEquals(0, World.toBlockCoordinate(0.25D));
        assertEquals(1, World.toBlockCoordinate(1.99D));
        assertEquals(2, World.toBlockCoordinate(2.01D));
    }

    @Test
    void convertsNegativeBlockCoordinatesToChunksUsingFloorDivision() {
        assertEquals(-1, World.toChunkCoordinate(-1));
        assertEquals(-1, World.toChunkCoordinate(-16));
        assertEquals(-2, World.toChunkCoordinate(-17));
        assertEquals(0, World.toChunkCoordinate(15));
        assertEquals(1, World.toChunkCoordinate(16));
    }

    @Test
    void rejectsNonFiniteAndOutOfRangeCoordinates() {
        assertThrows(IllegalArgumentException.class, () -> World.toBlockCoordinate(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> World.toBlockCoordinate(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> World.toBlockCoordinate(Integer.MAX_VALUE + 1.0D));
    }
}
