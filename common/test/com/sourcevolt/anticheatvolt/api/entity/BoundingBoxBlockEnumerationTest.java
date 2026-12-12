package com.sourcevolt.anticheatvolt.api.entity;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class BoundingBoxBlockEnumerationTest {

    @Test
    void floorsFractionalPositiveBoundsToEveryTouchedBlock() {
        assertArrayEquals(new long[] {0L, 1L}, BoundingBox.getBlockRange(0.8D, 1.2D));
    }

    @Test
    void floorsNegativeFractionalBoundsInsteadOfTruncatingTowardZero() {
        assertArrayEquals(new long[] {-2L, -1L}, BoundingBox.getBlockRange(-1.2D, -0.8D));
    }

    @Test
    void normalizesReversedBounds() {
        assertArrayEquals(new long[] {-2L, 1L}, BoundingBox.getBlockRange(1.2D, -1.2D));
    }


    @Test
    void excludesBlocksTouchedOnlyAtTheMaximumFace() {
        assertArrayEquals(new long[] {0L, 0L}, BoundingBox.getBlockRange(0.2D, 1.0D));
    }

    @Test
    void zeroWidthRangeContainsNoBlocks() {
        assertArrayEquals(new long[] {0L, -1L}, BoundingBox.getBlockRange(0.5D, 0.5D));
        assertEquals(0, BoundingBox.getBlockVolume(0, 2, 2));
    }

    @Test
    void computesSmallThreeDimensionalVolume() {
        assertEquals(8, BoundingBox.getBlockVolume(2, 2, 2));
    }

    @Test
    void refusesUnboundedOrOverflowingBlockEnumeration() {
        assertThrows(IllegalArgumentException.class, () -> BoundingBox.getBlockVolume(201, 201, 201));
        assertThrows(IllegalArgumentException.class, () -> BoundingBox.getBlockVolume(Long.MAX_VALUE, 2, 2));
    }

    @Test
    void rejectsNonFiniteOrOutOfRangeBounds() {
        assertThrows(IllegalArgumentException.class, () -> BoundingBox.getBlockRange(Double.NaN, 1.0D));
        assertThrows(IllegalArgumentException.class, () -> BoundingBox.getBlockRange(Integer.MAX_VALUE + 1.0D, 0.0D));
    }
}
