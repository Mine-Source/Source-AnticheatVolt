package com.sourcevolt.anticheatvolt.api.movement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MovementSimulatorTest {

    @Test
    void appliesAirGravityAndVerticalDragDeterministically() {
        MovementSimulator.State initial = new MovementSimulator.State(
                new MovementSimulator.Vec3(4.0D, 80.0D, -2.0D),
                new MovementSimulator.Vec3(0.0D, 0.0D, 0.0D), false, 10L);

        MovementSimulator.StepResult result = MovementSimulator.step(initial,
                MovementSimulator.Input.idle(0.0F), MovementSimulator.Environment.air(),
                MovementSimulator.Config.baseline(), MovementSimulator.NO_COLLISION);

        assertEquals(0.0D, result.requestedDelta.y, 1.0E-12D);
        assertEquals(-0.0784D, result.state.velocity.y, 1.0E-12D);
        assertEquals(80.0D, result.state.position.y, 1.0E-12D);
        assertEquals(11L, result.state.tick);
    }

    @Test
    void normalizesDiagonalInputBeforeApplyingAcceleration() {
        MovementSimulator.Config config = new MovementSimulator.Config(
                0.0D, 1.0D, 1.0D, 1.0D,
                1.0D, 0.0D, 1.0D,
                1.0D, 1.0D, 0.42D, 0.1D,
                0.2D, 0.8D, 0.04D, 0.15D, 0.2D);
        MovementSimulator.State initial = new MovementSimulator.State(
                new MovementSimulator.Vec3(0.0D, 64.0D, 0.0D),
                new MovementSimulator.Vec3(0.0D, 0.0D, 0.0D), false, 0L);
        MovementSimulator.Input diagonal = new MovementSimulator.Input(
                1.0D, 1.0D, 0.0D, false, false, false, -1);

        MovementSimulator.StepResult result = MovementSimulator.step(initial, diagonal,
                MovementSimulator.Environment.air(), config, MovementSimulator.NO_COLLISION);

        assertEquals(0.98D * Math.sqrt(0.5D), result.requestedDelta.x, 1.0E-12D);
        assertEquals(0.98D * Math.sqrt(0.5D), result.requestedDelta.z, 1.0E-12D);
        assertEquals(0.98D * Math.sqrt(0.5D), result.state.velocity.x, 1.0E-12D);
        assertEquals(0.98D * Math.sqrt(0.5D), result.state.velocity.z, 1.0E-12D);
    }

    @Test
    void groundedAccelerationUsesVanillaFrictionCoefficient() {
        MovementSimulator.State initial = new MovementSimulator.State(
                new MovementSimulator.Vec3(0.0D, 64.0D, 0.0D),
                new MovementSimulator.Vec3(0.0D, 0.0D, 0.0D), true, 0L);
        MovementSimulator.Input forward = new MovementSimulator.Input(
                1.0D, 0.0D, 0.0D, false, false, false, -1);
        MovementSimulator.Environment ground = new MovementSimulator.Environment(
                true, false, false, 0.6D);

        MovementSimulator.StepResult result = MovementSimulator.step(initial, forward,
                ground, MovementSimulator.Config.baseline(), MovementSimulator.NO_COLLISION);

        double slipperiness = 0.6D;
        double expectedAcceleration = 0.1D * (0.21600002D
                / (slipperiness * slipperiness * slipperiness));
        assertEquals(expectedAcceleration * 0.98D, result.requestedDelta.z, 1.0E-12D);
    }

    @Test
    void collisionClippingResetsOnlyTheBlockedVelocityAxes() {
        MovementSimulator.State initial = new MovementSimulator.State(
                new MovementSimulator.Vec3(0.0D, 64.0D, 0.0D),
                new MovementSimulator.Vec3(0.2D, 0.0D, 0.3D), false, 0L);
        MovementSimulator.CollisionResolver resolver = (position, requested, environment) ->
                new MovementSimulator.CollisionResult(
                        new MovementSimulator.Vec3(0.05D, requested.y, 0.0D),
                        true, false, true, false);

        MovementSimulator.StepResult result = MovementSimulator.step(initial,
                MovementSimulator.Input.idle(0.0F), MovementSimulator.Environment.air(),
                MovementSimulator.Config.baseline(), resolver);

        assertEquals(0.0D, result.state.velocity.x, 0.0D);
        assertEquals((result.requestedDelta.y - MovementSimulator.Config.baseline().gravity)
                * MovementSimulator.Config.baseline().verticalDrag, result.state.velocity.y, 1.0E-12D);
        assertEquals(0.0D, result.state.velocity.z, 0.0D);
        assertEquals(0.05D, result.state.position.x, 0.0D);
        assertTrue(result.collision.collidedX);
        assertTrue(result.collision.collidedZ);
    }

    @Test
    void waterHorizontalAndVerticalDragAreIndependent() {
        MovementSimulator.Config config = new MovementSimulator.Config(
                0.0D, 1.0D, 1.0D, 1.0D,
                0.0D, 0.0D, 0.0D,
                1.0D, 1.0D, 0.42D, 0.1D,
                0.2D, 0.6D, 0.8D, 0.0D, 0.15D, 0.2D);
        MovementSimulator.State initial = new MovementSimulator.State(
                new MovementSimulator.Vec3(0.0D, 64.0D, 0.0D),
                new MovementSimulator.Vec3(1.0D, 1.0D, 0.0D), false, 0L);
        MovementSimulator.Environment water = new MovementSimulator.Environment(
                false, true, false, 0.6D);

        MovementSimulator.StepResult result = MovementSimulator.step(initial,
                MovementSimulator.Input.idle(0.0F), water, config, MovementSimulator.NO_COLLISION);

        assertEquals(0.6D, result.state.velocity.x, 1.0E-12D);
        assertEquals(0.8D, result.state.velocity.y, 1.0E-12D);
    }

    @Test
    void legacyConfigConstructorKeepsItsSingleWaterDragForBothAxes() {
        MovementSimulator.Config config = new MovementSimulator.Config(
                0.08D, 0.98D, 0.91D, 0.91D,
                0.1D, 1.0D, 0.02D,
                1.3D, 0.3D, 0.42D, 0.1D,
                0.2D, 0.73D, 0.04D, 0.15D, 0.2D);

        assertEquals(0.73D, config.waterHorizontalDrag, 0.0D);
        assertEquals(0.73D, config.waterVerticalDrag, 0.0D);
    }

    @Test
    void movementPredictionIsPeriodicForEquivalentYawAngles() {
        MovementSimulator.State initial = new MovementSimulator.State(
                new MovementSimulator.Vec3(0.0D, 64.0D, 0.0D),
                new MovementSimulator.Vec3(0.0D, 0.0D, 0.0D), false, 0L);
        MovementSimulator.Config config = new MovementSimulator.Config(
                0.0D, 1.0D, 1.0D, 1.0D,
                1.0D, 0.0D, 1.0D,
                1.0D, 1.0D, 0.42D, 0.1D,
                0.2D, 0.8D, 0.04D, 0.15D, 0.2D);

        MovementSimulator.StepResult zero = MovementSimulator.step(initial,
                new MovementSimulator.Input(1.0D, 0.0D, 0.0D, false, false, false, -1),
                MovementSimulator.Environment.air(), config, MovementSimulator.NO_COLLISION);
        MovementSimulator.StepResult fullTurn = MovementSimulator.step(initial,
                new MovementSimulator.Input(1.0D, 0.0D, 360.0D, false, false, false, -1),
                MovementSimulator.Environment.air(), config, MovementSimulator.NO_COLLISION);
        MovementSimulator.StepResult largeRotation = MovementSimulator.step(initial,
                new MovementSimulator.Input(1.0D, 0.0D, 360000.0D, false, false, false, -1),
                MovementSimulator.Environment.air(), config, MovementSimulator.NO_COLLISION);

        assertEquals(zero.requestedDelta.x, fullTurn.requestedDelta.x, 1.0E-12D);
        assertEquals(zero.requestedDelta.z, fullTurn.requestedDelta.z, 1.0E-12D);
        assertEquals(zero.requestedDelta.x, largeRotation.requestedDelta.x, 1.0E-12D);
        assertEquals(zero.requestedDelta.z, largeRotation.requestedDelta.z, 1.0E-12D);
    }

    @Test
    void rejectsInvalidEnvironmentAndTickOverflowInsteadOfProducingCorruptState() {
        MovementSimulator.State initial = new MovementSimulator.State(
                new MovementSimulator.Vec3(0.0D, 64.0D, 0.0D),
                new MovementSimulator.Vec3(0.0D, 0.0D, 0.0D), false, 0L);

        assertThrows(IllegalArgumentException.class, () -> MovementSimulator.step(initial,
                MovementSimulator.Input.idle(0.0F),
                new MovementSimulator.Environment(false, false, false, Double.NaN),
                MovementSimulator.Config.baseline(), MovementSimulator.NO_COLLISION));

        MovementSimulator.State lastTick = new MovementSimulator.State(
                initial.position, initial.velocity, false, Long.MAX_VALUE);
        java.util.concurrent.atomic.AtomicBoolean collisionResolverCalled =
                new java.util.concurrent.atomic.AtomicBoolean(false);
        MovementSimulator.CollisionResolver resolver = (position, delta, environment) -> {
            collisionResolverCalled.set(true);
            return new MovementSimulator.CollisionResult(delta, false, false, false, false);
        };
        assertThrows(IllegalArgumentException.class, () -> MovementSimulator.step(lastTick,
                MovementSimulator.Input.idle(0.0F), MovementSimulator.Environment.air(),
                MovementSimulator.Config.baseline(), resolver));
        assertEquals(false, collisionResolverCalled.get(),
                "An exhausted tick counter must be rejected before platform collision queries.");
    }
}
