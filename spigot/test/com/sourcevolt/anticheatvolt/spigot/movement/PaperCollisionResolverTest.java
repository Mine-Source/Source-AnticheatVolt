package com.sourcevolt.anticheatvolt.spigot.movement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
    void stepsUpOntoHalfBlockOnlyWhenGroundedAndHorizontalProgressImproves() {
        BoundingBox player = new BoundingBox(0, 0, 0, 0.6, 1.8, 0.6);
        BoundingBox halfBlock = new BoundingBox(0.6, 0, 0, 1.1, 0.5, 0.6);
        Predicate<BoundingBox> collision = candidate -> candidate.overlaps(halfBlock);
        com.sourcevolt.anticheatvolt.api.movement.MovementSimulator.Vec3 delta =
                new com.sourcevolt.anticheatvolt.api.movement.MovementSimulator.Vec3(0.5, 0, 0);

        var grounded = PaperCollisionResolver.resolveBoundingBox(player, delta, true, collision);
        assertEquals(0.5D, grounded.actualDelta.x, 0.001D);
        assertEquals(0.5D, grounded.actualDelta.y, 0.001D);
        assertTrue(grounded.onGround);

        var airborne = PaperCollisionResolver.resolveBoundingBox(player, delta, false, collision);
        assertEquals(0.0D, airborne.actualDelta.x, 0.001D);
        assertEquals(0.0D, airborne.actualDelta.y, 0.001D);
    }

    @Test
    void respectsAttributeDrivenStepHeightInsteadOfAlwaysUsingPointSix() {
        BoundingBox player = new BoundingBox(0, 0, 0, 0.6, 1.8, 0.6);
        BoundingBox halfBlock = new BoundingBox(0.6, 0, 0, 1.1, 0.5, 0.6);
        Predicate<BoundingBox> collision = candidate -> candidate.overlaps(halfBlock);
        var result = PaperCollisionResolver.resolveBoundingBox(player,
                new com.sourcevolt.anticheatvolt.api.movement.MovementSimulator.Vec3(0.5, 0, 0),
                true, collision, collision, 0.25D);
        assertEquals(0.0D, result.actualDelta.x, 0.001D);
        assertEquals(0.0D, result.actualDelta.y, 0.001D);
    }

    @Test
    void stepUpIsBlockedByLowCeiling() {
        BoundingBox player = new BoundingBox(0, 0, 0, 0.6, 1.8, 0.6);
        BoundingBox halfBlock = new BoundingBox(0.6, 0, 0, 1.1, 0.5, 0.6);
        BoundingBox ceiling = new BoundingBox(0, 2.0, 0, 1.2, 2.2, 0.6);
        Predicate<BoundingBox> collision = candidate ->
                candidate.overlaps(halfBlock) || candidate.overlaps(ceiling);
        var result = PaperCollisionResolver.resolveBoundingBox(player,
                new com.sourcevolt.anticheatvolt.api.movement.MovementSimulator.Vec3(0.5, 0, 0),
                true, collision);
        assertEquals(0.0D, result.actualDelta.x, 0.001D);
    }

    @Test
    void rejectsMovementSweepsBeyondTheBoundedCollisionBudget() {
        BoundingBox player = new BoundingBox(0, 0, 0, 0.6, 1.8, 0.6);
        assertThrows(IllegalArgumentException.class, () -> PaperCollisionResolver.clipAxis(
                player, 16.01D, PaperCollisionResolver.Axis.X, ignored -> false));
    }

    @Test
    void usesDedicatedSupportProbeWhenResolvingGroundState() {
        BoundingBox player = new BoundingBox(0, 0, 0, 0.6, 1.8, 0.6);
        var result = PaperCollisionResolver.resolveBoundingBox(player,
                new com.sourcevolt.anticheatvolt.api.movement.MovementSimulator.Vec3(0.1, 0, 0),
                true, ignored -> false, ignored -> false);
        assertEquals(0.1D, result.actualDelta.x, 1.0E-9D);
        assertEquals(false, result.onGround);
    }

    @Test
    void sideWallContactDoesNotCountAsGroundSupport() {
        BoundingBox player = new BoundingBox(0, 0, 0, 0.6, 1.8, 0.6);
        BoundingBox sideWall = new BoundingBox(0.59, 0.5, 0, 0.8, 1.5, 0.6);
        var result = PaperCollisionResolver.resolveBoundingBox(player,
                new com.sourcevolt.anticheatvolt.api.movement.MovementSimulator.Vec3(0, 0, 0),
                false, ignored -> false, probe -> probe.overlaps(sideWall));
        assertEquals(false, result.onGround);
    }

    @Test
    void lowSideWallOverlapDoesNotCountAsGroundSupport() {
        BoundingBox player = new BoundingBox(0, 0, 0, 0.6, 1.8, 0.6);
        BoundingBox lowSideWall = new BoundingBox(0.59, -0.1, 0, 0.8, 0.3, 0.6);
        var result = PaperCollisionResolver.resolveBoundingBox(player,
                new com.sourcevolt.anticheatvolt.api.movement.MovementSimulator.Vec3(0, 0, 0),
                false, ignored -> false, probe -> probe.overlaps(lowSideWall));
        assertEquals(false, result.onGround);
    }

    @Test
    void floorContactStillCountsAsGroundSupport() {
        BoundingBox player = new BoundingBox(0, 0, 0, 0.6, 1.8, 0.6);
        BoundingBox floor = new BoundingBox(-1, -1, -1, 1, 0, 1);
        var result = PaperCollisionResolver.resolveBoundingBox(player,
                new com.sourcevolt.anticheatvolt.api.movement.MovementSimulator.Vec3(0, 0, 0),
                false, ignored -> false, probe -> probe.overlaps(floor));
        assertEquals(true, result.onGround);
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
