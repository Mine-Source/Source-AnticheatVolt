package com.sourcevolt.anticheatvolt.api.movement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

/**
 * Numerical robustness coverage for the isolated movement integrator.
 * These tests do not claim vanilla parity; they catch unstable state growth,
 * non-finite propagation and nondeterministic output over varied legal inputs.
 */
class MovementSimulatorPropertyTest {

    @Test
    void randomizedSupportedInputsRemainFiniteAndAdvanceExactlyOneTick() {
        final long seed = 0x4D4F56454D454E54L;
        Random random = new Random(seed);
        MovementSimulator.Config config = MovementSimulator.Config.baseline();

        for (int sample = 0; sample < 20_000; sample++) {
            MovementSimulator.State initial = new MovementSimulator.State(
                    new MovementSimulator.Vec3(
                            random.nextDouble() * 6000.0D - 3000.0D,
                            random.nextDouble() * 320.0D - 64.0D,
                            random.nextDouble() * 6000.0D - 3000.0D),
                    new MovementSimulator.Vec3(
                            random.nextDouble() * 1.2D - 0.6D,
                            random.nextDouble() * 1.2D - 0.6D,
                            random.nextDouble() * 1.2D - 0.6D),
                    random.nextBoolean(), sample);
            MovementSimulator.Input input = new MovementSimulator.Input(
                    random.nextDouble() * 2.0D - 1.0D,
                    random.nextDouble() * 2.0D - 1.0D,
                    random.nextDouble() * 2.0E9D - 1.0E9D,
                    random.nextInt(12) == 0,
                    random.nextBoolean(),
                    random.nextBoolean(),
                    random.nextInt(6) - 1);
            MovementSimulator.Environment environment = new MovementSimulator.Environment(
                    initial.onGround, false, false,
                    0.6D + random.nextDouble() * 0.6D);

            MovementSimulator.StepResult first = MovementSimulator.step(initial, input,
                    environment, config, MovementSimulator.NO_COLLISION);
            MovementSimulator.StepResult second = MovementSimulator.step(initial, input,
                    environment, config, MovementSimulator.NO_COLLISION);

            assertEquals(sample + 1L, first.state.tick, "seed=" + seed + " sample=" + sample);
            assertEquals(first.state.position.x, second.state.position.x, 0.0D);
            assertEquals(first.state.position.y, second.state.position.y, 0.0D);
            assertEquals(first.state.position.z, second.state.position.z, 0.0D);
            assertTrue(first.state.position.isFinite(), "seed=" + seed + " sample=" + sample);
            assertTrue(first.state.velocity.isFinite(), "seed=" + seed + " sample=" + sample);
            assertTrue(Double.isFinite(first.requestedDelta.x));
            assertTrue(Double.isFinite(first.requestedDelta.y));
            assertTrue(Double.isFinite(first.requestedDelta.z));
        }
    }
}
