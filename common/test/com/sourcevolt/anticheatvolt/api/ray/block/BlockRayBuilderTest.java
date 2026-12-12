package com.sourcevolt.anticheatvolt.api.ray.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.block.Block;
import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.api.impl.server.block.CompensatedBlock;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.impl.server.item.CompensatedMaterial;
import com.sourcevolt.anticheatvolt.api.location.Difficulty;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.location.Vector;
import com.sourcevolt.anticheatvolt.api.location.World;

class BlockRayBuilderTest {

    private static final Material AIR = new CompensatedMaterial("air");
    private static final Material STONE = new CompensatedMaterial("stone");

    private final World world = new EmptyWorld();
    private final Location origin = new Location(world, 0.5D, 64.0D, 0.5D);

    @Test
    void rejectsZeroDirectionInsteadOfCreatingAnUnboundedRay() {
        assertThrows(IllegalArgumentException.class,
                () -> new BlockRayBuilder(origin, Vector.ZERO).build());
    }

    @Test
    void rejectsNonFiniteDirection() {
        assertThrows(IllegalArgumentException.class,
                () -> new BlockRayBuilder(origin, new Vector(Double.NaN, 0.0D, 1.0D)).build());
        assertThrows(IllegalArgumentException.class,
                () -> new BlockRayBuilder(origin, new Vector(Double.POSITIVE_INFINITY, 0.0D, 1.0D)).build());
    }

    @Test
    void rejectsNonPositiveMaximumDistance() {
        assertThrows(IllegalArgumentException.class,
                () -> new BlockRayBuilder(origin, Vector.UNIT_Z).maxDistance(0).build());
        assertThrows(IllegalArgumentException.class,
                () -> new BlockRayBuilder(origin, Vector.UNIT_Z).maxDistance(-1).build());
    }

    @Test
    void ignoreAirFlagControlsWhetherAirIsInTheTransparentFilter() {
        assertEquals(true, new BlockRayBuilder(origin, Vector.UNIT_Z).build().getFilter().contains(AIR));
        assertEquals(false, new BlockRayBuilder(origin, Vector.UNIT_Z)
                .ignoreAir(false).build().getFilter().contains(AIR));
    }

    @Test
    void customTransparentFilterPreservesDefaultAirHandling() {
        BlockRay ray = new BlockRayBuilder(origin, Vector.UNIT_Z)
                .filter(STONE).build();

        assertEquals(true, ray.getFilter().contains(AIR));
        assertEquals(true, ray.getFilter().contains(STONE));
    }

    @Test
    void reportsFirstNonTransparentBlockInRayResult() {
        BlockRayResult result = new BlockRayBuilder(origin, Vector.UNIT_Z).build().compile();

        assertEquals(true, result.hasBlockExceptSearched());
        assertEquals(STONE, result.getType());
    }

    @Test
    void builderSnapshotsOriginAndDirection() {
        Location mutableOrigin = new Location(world, 0.5D, 64.0D, 0.5D);
        Vector mutableDirection = new Vector(0.0D, 0.0D, 2.0D);
        BlockRayBuilder builder = new BlockRayBuilder(mutableOrigin, mutableDirection);

        mutableOrigin.add(20.0D, 0.0D, 0.0D);
        mutableDirection.zero();

        BlockRay ray = builder.build();
        assertEquals(0.5D, ray.getBasePosition().getX(), 1.0E-9D);
        assertEquals(1.0D, ray.getVector().getZ(), 1.0E-9D);
    }

    @Test
    void targetPositionsAreSnapshottedAndExposedReadOnly() {
        Vector target = new Vector(4.0D, 65.0D, 4.0D);
        BlockRay ray = new BlockRayBuilder(origin, Vector.UNIT_Z)
                .neededPositions(target).build();

        target.setX(99.0D);
        assertEquals(4.0D, ray.getNeededPositions().get(0).getX(), 1.0E-9D);
        ray.getNeededPositions().get(0).setX(88.0D);
        assertEquals(4.0D, ray.getNeededPositions().get(0).getX(), 1.0E-9D);
        assertThrows(UnsupportedOperationException.class,
                () -> ray.getNeededPositions().clear());
    }

    @Test
    void materialArraysAreSnapshottedAtBuildTime() {
        Material[] transparent = {STONE};
        Material[] searched = {STONE};
        BlockRay ray = new BlockRayBuilder(origin, Vector.UNIT_Z)
                .filter(transparent)
                .ignoreAir(false)
                .neededType(searched)
                .build();

        transparent[0] = AIR;
        searched[0] = AIR;

        assertEquals(true, ray.getFilter().contains(STONE));
        assertEquals(false, ray.getFilter().contains(AIR));
        assertEquals(STONE, ray.getNeededType().get(0));
        assertThrows(UnsupportedOperationException.class,
                () -> ray.getNeededType().clear());
    }

    @Test
    void rejectsNullOrEmptyPositionTargets() {
        assertThrows(IllegalArgumentException.class,
                () -> new BlockRayBuilder(origin, Vector.UNIT_Z).neededPositions((List<Vector>) null));
        assertThrows(IllegalArgumentException.class,
                () -> new BlockRayBuilder(origin, Vector.UNIT_Z).neededPositions(Collections.emptyList()));
    }

    @Test
    void normalizingRayDirectionDoesNotMutateCallerVector() {
        Vector direction = new Vector(0.0D, 0.0D, 4.0D);

        new BlockRayBuilder(origin, direction).build();

        assertEquals(4.0D, direction.length(), 1.0E-9D);
    }

    private static final class EmptyWorld extends World {
        @Override
        public String getName() {
            return "ray-test";
        }

        @Override
        public Block getBlockAt0(int x, int y, int z) {
            return new CompensatedBlock(new Location(this, x, y, z), STONE);
        }

        @Override
        public Difficulty getDifficulty() {
            return Difficulty.NORMAL;
        }

        @Override
        public int getMaxHeight() {
            return 320;
        }

        @Override
        public int getMinHeight() {
            return -64;
        }

        @Override
        public List<Entity> getEntities() {
            return Collections.emptyList();
        }

        @Override
        public Optional<Entity> getEntityById(int id) {
            return Optional.empty();
        }

        @Override
        public List<Entity> getNearEntity(Location location, double distance) {
            return Collections.emptyList();
        }

        @Override
        public boolean isChunkLoaded(int chunkX, int chunkZ) {
            return true;
        }

        @Override
        public Object getDefault() {
            return this;
        }
    }
}
