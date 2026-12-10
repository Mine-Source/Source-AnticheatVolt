package com.sourcevolt.anticheatvolt.spigot.movement;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.function.Predicate;

import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.Test;

class PaperCollisionResolverTest {

    @Test
    void clipsPositiveAndNegativeHorizontalMovementAgainstCollisionProbe() {
        BoundingBox player = new BoundingBox(0, 0, 0, 1, 2, 1);
        BoundingBox eastWall = new BoundingBox(2, 0, 0, 3, 2, 1);
        BoundingBox westWall = new BoundingBox(-2, 0, 0, -1, 2, 1);

        assertEquals(1.0D, PaperCollisionResolver.clipAxis(player, 2.0D,
                PaperCollisionResolver.Axis.X, overlaps(eastWall)), 0.001D);
        assertEquals(-1.0D, PaperCollisionResolver.clipAxis(player, -2.0D,
                PaperCollisionResolver.Axis.X, overlaps(westWall)), 0.001D);
    }

    @Test
    void clipsVerticalMovementAndPreservesUnobstructedMotion() {
        BoundingBox player = new BoundingBox(0, 1, 0, 1, 3, 1);
        BoundingBox ceiling = new BoundingBox(0, 4, 0, 1, 5, 1);
        BoundingBox floor = new BoundingBox(0, -1, 0, 1, 0, 1);

        assertEquals(1.0D, PaperCollisionResolver.clipAxis(player, 2.0D,
                PaperCollisionResolver.Axis.Y, overlaps(ceiling)), 0.001D);
        assertEquals(-1.0D, PaperCollisionResolver.clipAxis(player, -2.0D,
                PaperCollisionResolver.Axis.Y, overlaps(floor)), 0.001D);
        assertEquals(0.35D, PaperCollisionResolver.clipAxis(player, 0.35D,
                PaperCollisionResolver.Axis.Y, ignored -> false), 1.0E-9D);
    }

    @Test
    void sweptSubstepsPreventTunnelingThroughThinObstacles() {
        BoundingBox player = new BoundingBox(0, 0, 0, 1, 2, 1);
        BoundingBox thinWall = new BoundingBox(1.1, 0, 0, 1.2, 2, 1);
        double clipped = PaperCollisionResolver.clipAxis(player, 2.0D,
                PaperCollisionResolver.Axis.X, overlaps(thinWall));
        assertEquals(0.1D, clipped, 0.001D);
    }

    @Test
    void ignoresOrthogonalObstaclesAndDoesNotMoveAnAlreadyCollidingBox() {
        BoundingBox player = new BoundingBox(0, 0, 0, 1, 2, 1);
        BoundingBox distant = new BoundingBox(2, 4, 2, 3, 5, 3);
        assertEquals(2.0D, PaperCollisionResolver.clipAxis(player, 2.0D,
                PaperCollisionResolver.Axis.X, overlaps(distant)), 1.0E-9D);
        assertEquals(0.0D, PaperCollisionResolver.clipAxis(player, 1.0D,
                PaperCollisionResolver.Axis.X, box -> box.overlaps(player)), 1.0E-9D);
    }

    private static Predicate<BoundingBox> overlaps(BoundingBox obstacle) {
        return candidate -> candidate.overlaps(obstacle);
    }
}
