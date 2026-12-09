package com.sourcevolt.anticheatvolt.api.location;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.block.Block;
import com.sourcevolt.anticheatvolt.api.entity.Entity;

class WorldCoordinateTest {

    @Test
    void convertsNegativeFractionalCoordinatesUsingFloor() {
        RecordingWorld world = new RecordingWorld();

        world.getBlockAt(-0.25D, -1.25D, 0.75D);

        assertEquals("-1:-2:0", world.lastCoordinates);
    }

    @Test
    void keepsPositiveFractionalCoordinatesInTheirContainingBlock() {
        RecordingWorld world = new RecordingWorld();

        world.getBlockAt(0.25D, 1.99D, 2.01D);

        assertEquals("0:1:2", world.lastCoordinates);
    }

    private static final class RecordingWorld extends World {
        private String lastCoordinates;

        @Override public String getName() { return "test"; }
        @Override public Object getDefault() { return null; }
        @Override public Block getBlockAt0(int x, int y, int z) {
            lastCoordinates = x + ":" + y + ":" + z;
            return null;
        }
        @Override public Difficulty getDifficulty() { return Difficulty.NORMAL; }
        @Override public int getMaxHeight() { return 320; }
        @Override public int getMinHeight() { return -64; }
        @Override public List<Entity> getEntities() { return Collections.emptyList(); }
        @Override public Optional<Entity> getEntityById(int id) { return Optional.empty(); }
        @Override public List<Entity> getNearEntity(Location loc, double distance) { return Collections.emptyList(); }
        @Override public boolean isChunkLoaded(int chunkX, int chunkZ) { return true; }
    }
}
