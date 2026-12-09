package com.sourcevolt.anticheatvolt.api.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.block.Block;
import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.api.location.Difficulty;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.location.World;

class BoundingBoxBlockEnumerationTest {

    @Test
    void enumeratesEveryBlockAcrossFractionalPositiveBoundaries() {
        RecordingWorld world = new RecordingWorld();
        BoundingBox box = new BoundingBox(0.8, 0.8, 0.8, 1.2, 1.2, 1.2);

        assertEquals(8, box.getBlocks(world).getBlocks().size());
        assertEquals(8, world.coordinates.size());
        for (int x = 0; x <= 1; x++) {
            for (int y = 0; y <= 1; y++) {
                for (int z = 0; z <= 1; z++) {
                    assertEquals(true, world.coordinates.contains(x + ":" + y + ":" + z));
                }
            }
        }
    }

    @Test
    void floorsNegativeFractionalCoordinatesInsteadOfTruncatingTowardZero() {
        RecordingWorld world = new RecordingWorld();
        BoundingBox box = new BoundingBox(-1.2, -1.2, -1.2, -0.8, -0.8, -0.8);

        assertEquals(8, box.getBlocks(world).getBlocks().size());
        for (int x = -2; x <= -1; x++) {
            for (int y = -2; y <= -1; y++) {
                for (int z = -2; z <= -1; z++) {
                    assertEquals(true, world.coordinates.contains(x + ":" + y + ":" + z));
                }
            }
        }
    }

    @Test
    void refusesUnboundedBlockEnumeration() {
        RecordingWorld world = new RecordingWorld();
        BoundingBox box = new BoundingBox(-100, -100, -100, 100, 100, 100);
        assertThrows(IllegalArgumentException.class, () -> box.getBlocks(world));
    }

    private static final class RecordingWorld extends World {
        private final List<String> coordinates = new ArrayList<>();

        @Override public String getName() { return "test"; }
        @Override public Object getDefault() { return null; }
        @Override public Block getBlockAt0(int x, int y, int z) {
            coordinates.add(x + ":" + y + ":" + z);
            return null;
        }
        @Override public Difficulty getDifficulty() { return Difficulty.NORMAL; }
        @Override public int getMaxHeight() { return 320; }
        @Override public int getMinHeight() { return -64; }
        @Override public List<Entity> getEntities() { return java.util.Collections.emptyList(); }
        @Override public Optional<Entity> getEntityById(int id) { return Optional.empty(); }
        @Override public List<Entity> getNearEntity(Location loc, double distance) { return java.util.Collections.emptyList(); }
        @Override public boolean isChunkLoaded(int chunkX, int chunkZ) { return true; }
    }
}
