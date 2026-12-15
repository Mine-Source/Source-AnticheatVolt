package com.sourcevolt.anticheatvolt.api.movement;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MovementSimulationTest {
    @Test
    void movementIsDeterministicAndTickAdvances() {
        MovementSimulator.State start = new MovementSimulator.State(
                new MovementSimulator.Vec3(0, 10, 0), new MovementSimulator.Vec3(0, 0, 0), false, 4);
        MovementSimulator.Input input = new MovementSimulator.Input(1, 0, 0, false, true, false, -1);
        MovementSimulator.StepResult first = MovementSimulator.step(start, input,
                MovementSimulator.Environment.air(), MovementSimulator.Config.baseline(),
                MovementSimulator.NO_COLLISION);
        MovementSimulator.StepResult second = MovementSimulator.step(start, input,
                MovementSimulator.Environment.air(), MovementSimulator.Config.baseline(),
                MovementSimulator.NO_COLLISION);
        assertEquals(5, first.state.tick);
        assertEquals(first.state.position.x, second.state.position.x, 0.0D);
        assertEquals(first.state.position.y, second.state.position.y, 0.0D);
        assertEquals(first.state.position.z, second.state.position.z, 0.0D);
    }

    @Test
    void groundDragAndAccelerationScaleWithVanillaSurfaceFriction() {
        MovementSimulator.Config config = MovementSimulator.Config.baseline();
        MovementSimulator.State moving = new MovementSimulator.State(
                new MovementSimulator.Vec3(0, 64, 0), new MovementSimulator.Vec3(1, 0, 0), true, 0);
        MovementSimulator.StepResult stoneDrag = MovementSimulator.step(moving,
                MovementSimulator.Input.idle(0),
                new MovementSimulator.Environment(true, false, false, 0.6D),
                config, MovementSimulator.NO_COLLISION);
        assertEquals(0.546D, stoneDrag.state.velocity.x, 1.0E-9D);

        MovementSimulator.State still = new MovementSimulator.State(
                new MovementSimulator.Vec3(0, 64, 0), new MovementSimulator.Vec3(0, 0, 0), true, 0);
        MovementSimulator.Input forward = new MovementSimulator.Input(1, 0, 0,
                false, false, false, -1);
        MovementSimulator.StepResult stoneAcceleration = MovementSimulator.step(still, forward,
                new MovementSimulator.Environment(true, false, false, 0.6D),
                config, MovementSimulator.NO_COLLISION);
        MovementSimulator.StepResult iceAcceleration = MovementSimulator.step(still, forward,
                new MovementSimulator.Environment(true, false, false, 0.98D),
                config, MovementSimulator.NO_COLLISION);
        assertEquals(0.098D, stoneAcceleration.requestedDelta.z, 1.0E-6D);
        assertEquals(0.053508D, stoneAcceleration.state.velocity.z, 1.0E-6D);
        assertTrue(iceAcceleration.state.velocity.z < stoneAcceleration.state.velocity.z);
    }

    @Test
    void digitalMovementMatchesVanilla1211SpeedBenchmarks() {
        MovementSimulator.Config base = MovementSimulator.Config.baseline();
        MovementSimulator.Input walk = new MovementSimulator.Input(1, 0, 0, false, false, false, -1);
        MovementSimulator.Input diagonal = new MovementSimulator.Input(1, 1, 0, false, false, false, -1);
        MovementSimulator.Input sneak = new MovementSimulator.Input(1, 0, 0, false, false, true, -1);

        MovementSimulator.Config sprintAttributes = new MovementSimulator.Config(
                base.gravity, base.verticalDrag, base.airDrag, base.groundFriction,
                0.13D, base.groundAcceleration, base.airAcceleration,
                1.0D, base.sneakMultiplier, base.jumpVelocity, base.jumpBoostPerLevel,
                base.waterSpeedMultiplier, base.waterHorizontalDrag, base.waterVerticalDrag,
                base.waterJumpAcceleration, base.climbHorizontalLimit, base.climbVerticalLimit);
        MovementSimulator.Input sprint = new MovementSimulator.Input(1, 0, 0, false, true, false, -1);

        assertEquals(4.317D, steadyStateBlocksPerSecond(base, walk), 0.02D);
        assertEquals(4.405D, steadyStateBlocksPerSecond(base, diagonal), 0.02D);
        assertEquals(5.612D, steadyStateBlocksPerSecond(sprintAttributes, sprint), 0.02D);
        assertEquals(1.295D, steadyStateBlocksPerSecond(base, sneak), 0.02D);
    }

    private static double steadyStateBlocksPerSecond(MovementSimulator.Config config,
            MovementSimulator.Input input) {
        MovementSimulator.State state = new MovementSimulator.State(
                new MovementSimulator.Vec3(0, 64, 0), new MovementSimulator.Vec3(0, 0, 0), true, 0);
        MovementSimulator.Environment ground = new MovementSimulator.Environment(true, false, false, 0.6D);
        MovementSimulator.CollisionResolver floor = (position, delta, environment) ->
                new MovementSimulator.CollisionResult(
                        new MovementSimulator.Vec3(delta.x, 0.0D, delta.z), false, true, false, true);
        MovementSimulator.StepResult last = null;
        for (int tick = 0; tick < 200; tick++) {
            last = MovementSimulator.step(state, input, ground, config, floor);
            state = last.state;
        }
        return Math.hypot(last.actualDelta.x, last.actualDelta.z) * 20.0D;
    }

    @Test
    void movementInputUsesTheSuppliedViewRotation() {
        MovementSimulator.State start = new MovementSimulator.State(
                new MovementSimulator.Vec3(0, 64, 0), new MovementSimulator.Vec3(0, 0, 0), false, 0);
        MovementSimulator.Config config = MovementSimulator.Config.baseline();
        MovementSimulator.StepResult facingSouth = MovementSimulator.step(start,
                new MovementSimulator.Input(1, 0, 0, false, false, false, -1),
                MovementSimulator.Environment.air(), config, MovementSimulator.NO_COLLISION);
        MovementSimulator.StepResult facingWest = MovementSimulator.step(start,
                new MovementSimulator.Input(1, 0, 90, false, false, false, -1),
                MovementSimulator.Environment.air(), config, MovementSimulator.NO_COLLISION);

        assertTrue(facingSouth.actualDelta.z > 0.0D);
        assertEquals(0.0D, facingSouth.actualDelta.x, 1.0E-9D);
        assertTrue(facingWest.actualDelta.x < 0.0D);
        assertEquals(0.0D, facingWest.actualDelta.z, 1.0E-9D);
    }

    @Test
    void strafeUsesMinecraftLeftPositiveCoordinateConvention() {
        MovementSimulator.Config config = new MovementSimulator.Config(
                0.0D, 1.0D, 1.0D, 1.0D,
                1.0D, 0.0D, 1.0D,
                1.0D, 1.0D, 0.42D, 0.1D,
                0.2D, 0.8D, 0.04D, 0.15D, 0.2D);
        MovementSimulator.State start = new MovementSimulator.State(
                new MovementSimulator.Vec3(0, 64, 0), new MovementSimulator.Vec3(0, 0, 0), false, 0);
        MovementSimulator.StepResult left = MovementSimulator.step(start,
                new MovementSimulator.Input(0, 1, 0, false, false, false, -1),
                MovementSimulator.Environment.air(), config, MovementSimulator.NO_COLLISION);
        MovementSimulator.StepResult right = MovementSimulator.step(start,
                new MovementSimulator.Input(0, -1, 0, false, false, false, -1),
                MovementSimulator.Environment.air(), config, MovementSimulator.NO_COLLISION);
        assertTrue(left.actualDelta.x > 0.0D);
        assertTrue(right.actualDelta.x < 0.0D);
        assertEquals(0.0D, left.actualDelta.z, 1.0E-12D);
        assertEquals(0.0D, right.actualDelta.z, 1.0E-12D);
    }

    @Test
    void collisionRemovesVelocityOnBlockedAxes() {
        MovementSimulator.State start = new MovementSimulator.State(
                new MovementSimulator.Vec3(0, 0, 0), new MovementSimulator.Vec3(0, 0, 0), true, 0);
        MovementSimulator.CollisionResolver wall = (position, delta, environment) ->
                new MovementSimulator.CollisionResult(new MovementSimulator.Vec3(0, delta.y, delta.z),
                        true, false, false, true);
        MovementSimulator.StepResult result = MovementSimulator.step(start,
                new MovementSimulator.Input(1, 0, 0, false, false, false, -1),
                new MovementSimulator.Environment(true, false, false, 0.6D),
                MovementSimulator.Config.baseline(), wall);
        assertEquals(0.0D, result.state.velocity.x, 0.0D);
        assertEquals(0.0D, result.state.position.x, 0.0D);
    }

    @Test
    void jumpRequiresGroundAndAppliesBoost() {
        MovementSimulator.State grounded = new MovementSimulator.State(
                new MovementSimulator.Vec3(0, 0, 0), new MovementSimulator.Vec3(0, 0, 0), true, 0);
        MovementSimulator.StepResult jump = MovementSimulator.step(grounded,
                new MovementSimulator.Input(0, 0, 0, true, false, false, 1),
                new MovementSimulator.Environment(true, false, false, 0.6D),
                MovementSimulator.Config.baseline(), MovementSimulator.NO_COLLISION);
        assertEquals((0.62D - MovementSimulator.Config.baseline().gravity)
                * MovementSimulator.Config.baseline().verticalDrag, jump.state.velocity.y, 1.0E-9D);
        MovementSimulator.State airborne = new MovementSimulator.State(grounded.position,
                grounded.velocity, false, 0);
        MovementSimulator.StepResult noDoubleJump = MovementSimulator.step(airborne,
                new MovementSimulator.Input(0, 0, 0, true, false, false, -1),
                MovementSimulator.Environment.air(), MovementSimulator.Config.baseline(),
                MovementSimulator.NO_COLLISION);
        assertTrue(noDoubleJump.state.velocity.y < 0.0D);
    }

    @Test
    void sprintJumpAddsVanillaFacingDirectionImpulse() {
        MovementSimulator.State grounded = new MovementSimulator.State(
                new MovementSimulator.Vec3(0, 64, 0), new MovementSimulator.Vec3(0, 0, 0), true, 0);
        MovementSimulator.Config config = MovementSimulator.Config.baseline();

        MovementSimulator.StepResult normalJump = MovementSimulator.step(grounded,
                new MovementSimulator.Input(0, 0, 0, true, false, false, -1),
                new MovementSimulator.Environment(true, false, false, 0.6D),
                config, MovementSimulator.NO_COLLISION);
        MovementSimulator.StepResult sprintJump = MovementSimulator.step(grounded,
                new MovementSimulator.Input(0, 0, 0, true, true, false, -1),
                new MovementSimulator.Environment(true, false, false, 0.6D),
                config, MovementSimulator.NO_COLLISION);
        MovementSimulator.StepResult rotatedSprintJump = MovementSimulator.step(grounded,
                new MovementSimulator.Input(0, 0, 90, true, true, false, -1),
                new MovementSimulator.Environment(true, false, false, 0.6D),
                config, MovementSimulator.NO_COLLISION);

        assertEquals(0.0D, normalJump.actualDelta.x, 1.0E-9D);
        assertEquals(0.0D, normalJump.actualDelta.z, 1.0E-9D);
        assertEquals(0.2D, sprintJump.actualDelta.z, 1.0E-9D);
        assertEquals(-0.2D, rotatedSprintJump.actualDelta.x, 1.0E-9D);
        assertEquals((0.42D - config.gravity) * config.verticalDrag,
                sprintJump.state.velocity.y, 1.0E-9D);
    }

    @Test
    void invalidSnapshotsAreRejected() {
        MovementSimulator.State state = new MovementSimulator.State(
                new MovementSimulator.Vec3(0, 0, 0), new MovementSimulator.Vec3(0, 0, 0), false, 0);
        assertThrows(IllegalArgumentException.class, () -> MovementSimulator.step(state,
                new MovementSimulator.Input(Double.NaN, 0, 0, false, false, false, -1),
                MovementSimulator.Environment.air(), MovementSimulator.Config.baseline(),
                MovementSimulator.NO_COLLISION));
    }

    @Test
    void historyIsBoundedOrderedAndWorldScoped() {
        MovementHistory history = new MovementHistory(3);
        history.add(frame(1, 10, "world", 1));
        history.add(frame(2, 20, "world", 2));
        history.add(frame(3, 30, "world", 3));
        history.add(frame(4, 40, "world", 4));
        history.add(frame(3, 35, "world", 99)); // stale frame is ignored
        assertEquals(3, history.size());
        assertEquals(2, history.snapshot().get(0).tick);
        assertEquals(3, history.atOrBefore(35).tick);
        history.add(frame(5, 50, "nether", 5));
        history.add(frame(4, 60, "world", 99)); // delayed stale frame from the old world
        assertEquals(1, history.size());
        assertEquals("nether", history.latest().world);
    }

    @Test
    void movementHistoryAcceptsNewerPoseSnapshotWithinSameTick() {
        MovementHistory history = new MovementHistory(4);
        history.add(new MovementHistory.Frame(3, 100L, "world",
                1, 64, 1, 0, 0, 0, 0, 0, true, false, 1.62D));
        history.add(new MovementHistory.Frame(3, 120L, "world",
                1, 64, 1, 0, 0, 0, 0, 0, true, false, 1.27D));
        assertEquals(2, history.size());
        assertEquals(1.27D, history.atOrBefore(120L).eyeHeight, 0.0D);
        assertEquals(1.62D, history.atOrBefore(110L).eyeHeight, 0.0D);
    }

    @Test
    void movementHistoryRetainsPoseSpecificEyeHeight() {
        MovementHistory.Frame frame = new MovementHistory.Frame(1, 10, "world",
                0, 64, 0, 0, 0, 0, 0, 0, false, false, 1.27D);
        assertEquals(1.27D, frame.eyeHeight, 0.0D);
        assertThrows(IllegalArgumentException.class, () -> new MovementHistory.Frame(2, 20, "world",
                0, 64, 0, 0, 0, 0, 0, 0, false, false, 4.0D));
    }

    private static MovementHistory.Frame frame(long tick, long time, String world, double x) {
        return new MovementHistory.Frame(tick, time, world, x, 0, 0, 0, 0, 0, 0, 0, true, false);
    }
}
