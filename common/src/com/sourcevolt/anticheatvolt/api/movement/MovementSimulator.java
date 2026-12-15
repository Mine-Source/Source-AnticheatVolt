package com.sourcevolt.anticheatvolt.api.movement;

/**
 * Deterministic, platform-independent movement integrator.
 *
 * <p>This is a prediction primitive, not a claim of bit-for-bit vanilla parity.
 * Server-specific inputs (surface friction, potion modifiers, fluids, vehicle
 * state and collision results) must be supplied from an authoritative snapshot.
 * It never reads Bukkit state and is safe to run in isolated tests.</p>
 */
public final class MovementSimulator {
    /** Vanilla keyboard input scale, retained after digital diagonal normalization. */
    private static final double VANILLA_INPUT_FRICTION = 0.98D;

    private MovementSimulator() {
    }

    public static StepResult step(State state, Input input, Environment environment, Config config,
                                  CollisionResolver collisionResolver) {
        require(state, input, environment, config);
        if (collisionResolver == null) {
            throw new IllegalArgumentException("Collision resolver cannot be null");
        }

        double vx = state.velocity.x;
        double vy = state.velocity.y;
        double vz = state.velocity.z;
        double horizontalDrag = environment.onGround
                ? config.groundFriction * environment.surfaceFriction : config.airDrag;
        horizontalDrag = clamp(horizontalDrag, 0.0D, 1.0D);
        double verticalDrag = environment.inWater ? config.waterVerticalDrag : config.verticalDrag;

        if (environment.climbing) {
            vx = clamp(vx, -config.climbHorizontalLimit, config.climbHorizontalLimit);
            vz = clamp(vz, -config.climbHorizontalLimit, config.climbHorizontalLimit);
            vy = clamp(vy, -config.climbVerticalLimit, config.climbVerticalLimit);
        } else {
            double forward = clamp(input.forward, -1.0D, 1.0D);
            double strafe = clamp(input.strafe, -1.0D, 1.0D);
            double magnitude = Math.sqrt(forward * forward + strafe * strafe);
            if (magnitude > 1.0D) {
                forward /= magnitude;
                strafe /= magnitude;
            }

            // Reduce protocol rotations before trig; huge but finite yaw values otherwise lose precision.
            double radians = Math.toRadians(Math.IEEEremainder(input.yaw, 360.0D));
            double sin = Math.sin(radians);
            double cos = Math.cos(radians);
            // PlayerInput exposes digital key states, not the transformed client vector.
            // Vanilla applies 0.98, then its square-direction correction. For the
            // digital 45-degree diagonal, that correction restores unit magnitude;
            // cardinal input retains the 0.98 scale.
            double inputScale = VANILLA_INPUT_FRICTION;
            if (Math.abs(forward) > 1.0E-9D && Math.abs(strafe) > 1.0E-9D) {
                inputScale = 1.0D;
            }
            double moveX = (strafe * cos - forward * sin) * inputScale;
            double moveZ = (forward * cos + strafe * sin) * inputScale;
            double modifier = config.movementSpeed
                    * (input.sprinting ? config.sprintMultiplier : 1.0D)
                    * (input.sneaking ? config.sneakMultiplier : 1.0D)
                    * (environment.inWater ? config.waterSpeedMultiplier : 1.0D);
            // Vanilla ground acceleration is movementSpeed * 0.21600002
            // divided by the supporting block's slipperiness cubed. The 0.91
            // horizontal drag is applied separately after the move below.
            double slipperiness = Math.max(0.1D, environment.surfaceFriction);
            double groundFactor = 0.21600002D / (slipperiness * slipperiness * slipperiness);
            double acceleration = environment.onGround
                    ? config.groundAcceleration * groundFactor : config.airAcceleration;
            // Vanilla adds acceleration before moving, then applies friction
            // to the resulting velocity for the next tick.
            vx += moveX * modifier * acceleration;
            vz += moveZ * modifier * acceleration;

            if (input.jump && environment.onGround && !environment.inWater) {
                vy = config.jumpVelocity + Math.max(0, input.jumpBoostAmplifier + 1) * config.jumpBoostPerLevel;
                if (input.sprinting) {
                    vx -= Math.sin(radians) * 0.2D;
                    vz += Math.cos(radians) * 0.2D;
                }
            } else if (environment.inWater) {
                vy += input.jump ? config.waterJumpAcceleration : 0.0D;
            }
            // LivingEntity travel moves with the incoming vertical velocity first.
            // Gravity is applied after collision/movement, followed by vertical drag.
            // Applying gravity before the move shifts every airborne sample by 0.08 blocks.
        }

        Vec3 requested = new Vec3(vx, vy, vz);
        CollisionResult collision = collisionResolver.resolve(state.position, requested, environment);
        if (collision == null || collision.actualDelta == null) {
            throw new IllegalStateException("Collision resolver returned no result");
        }
        Vec3 actual = collision.actualDelta;
        double nextHorizontalDrag = environment.climbing ? 1.0D
                : environment.inWater ? config.waterHorizontalDrag : horizontalDrag;
        double nextVerticalDrag = environment.climbing ? 1.0D : verticalDrag;
        double nextVerticalVelocity;
        if (collision.collidedY) {
            nextVerticalVelocity = 0.0D;
        } else if (environment.climbing) {
            nextVerticalVelocity = vy;
        } else if (environment.inWater) {
            nextVerticalVelocity = vy * nextVerticalDrag;
        } else {
            nextVerticalVelocity = (vy - config.gravity) * nextVerticalDrag;
        }
        Vec3 nextVelocity = new Vec3(
                collision.collidedX ? 0.0D : vx * nextHorizontalDrag,
                nextVerticalVelocity,
                collision.collidedZ ? 0.0D : vz * nextHorizontalDrag);
        State next = new State(state.position.add(actual), nextVelocity, collision.onGround, state.tick + 1L);
        return new StepResult(next, requested, actual, collision);
    }

    private static void require(State state, Input input, Environment environment, Config config) {
        if (state == null || input == null || environment == null || config == null) {
            throw new IllegalArgumentException("Movement inputs cannot be null");
        }
        if (state.tick < 0 || state.tick == Long.MAX_VALUE
                || !state.position.isFinite() || !state.velocity.isFinite()
                || !Double.isFinite(input.forward) || !Double.isFinite(input.strafe)
                || !Double.isFinite(input.yaw) || !Double.isFinite(environment.surfaceFriction)
                || environment.surfaceFriction < 0.0D || environment.surfaceFriction > 1.2D
                || input.jumpBoostAmplifier < -1 || input.jumpBoostAmplifier > 255 || !config.isValid()) {
            throw new IllegalArgumentException("Movement snapshot contains invalid values");
        }
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public interface CollisionResolver {
        CollisionResult resolve(Vec3 position, Vec3 requestedDelta, Environment environment);
    }

    public static final CollisionResolver NO_COLLISION = (position, delta, environment) ->
            new CollisionResult(delta, false, false, false, false);

    public static final class Vec3 {
        public final double x, y, z;
        public Vec3(double x, double y, double z) {
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
                throw new IllegalArgumentException("Vector must be finite");
            }
            this.x = x; this.y = y; this.z = z;
        }
        public Vec3 add(Vec3 other) { return new Vec3(x + other.x, y + other.y, z + other.z); }
        public boolean isFinite() { return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z); }
    }

    public static final class State {
        public final Vec3 position, velocity;
        public final boolean onGround;
        public final long tick;
        public State(Vec3 position, Vec3 velocity, boolean onGround, long tick) {
            if (position == null || velocity == null || tick < 0) throw new IllegalArgumentException("Invalid state");
            this.position = position; this.velocity = velocity; this.onGround = onGround; this.tick = tick;
        }
    }

    public static final class Input {
        public final double forward, strafe, yaw;
        public final boolean jump, sprinting, sneaking;
        public final int jumpBoostAmplifier;
        public Input(double forward, double strafe, double yaw, boolean jump, boolean sprinting,
                     boolean sneaking, int jumpBoostAmplifier) {
            this.forward = forward; this.strafe = strafe; this.yaw = yaw;
            this.jump = jump; this.sprinting = sprinting; this.sneaking = sneaking;
            this.jumpBoostAmplifier = jumpBoostAmplifier;
        }
        public static Input idle(float yaw) { return new Input(0, 0, yaw, false, false, false, -1); }
    }

    public static final class Environment {
        public final boolean onGround, inWater, climbing;
        public final double surfaceFriction;
        public Environment(boolean onGround, boolean inWater, boolean climbing, double surfaceFriction) {
            this.onGround = onGround; this.inWater = inWater; this.climbing = climbing;
            this.surfaceFriction = surfaceFriction;
        }
        public static Environment air() { return new Environment(false, false, false, 0.6D); }
    }

    public static final class CollisionResult {
        public final Vec3 actualDelta;
        public final boolean collidedX, collidedY, collidedZ, onGround;
        public CollisionResult(Vec3 actualDelta, boolean collidedX, boolean collidedY,
                               boolean collidedZ, boolean onGround) {
            if (actualDelta == null || !actualDelta.isFinite()) throw new IllegalArgumentException("Invalid collision delta");
            this.actualDelta = actualDelta; this.collidedX = collidedX; this.collidedY = collidedY;
            this.collidedZ = collidedZ; this.onGround = onGround;
        }
    }

    public static final class StepResult {
        public final State state;
        public final Vec3 requestedDelta, actualDelta;
        public final CollisionResult collision;
        private StepResult(State state, Vec3 requestedDelta, Vec3 actualDelta, CollisionResult collision) {
            this.state = state; this.requestedDelta = requestedDelta;
            this.actualDelta = actualDelta; this.collision = collision;
        }
    }

    public static final class Config {
        public final double gravity, verticalDrag, airDrag, groundFriction;
        public final double movementSpeed, groundAcceleration, airAcceleration;
        public final double sprintMultiplier, sneakMultiplier, jumpVelocity, jumpBoostPerLevel;
        public final double waterSpeedMultiplier, waterHorizontalDrag, waterVerticalDrag, waterJumpAcceleration;
        public final double climbHorizontalLimit, climbVerticalLimit;

        public Config(double gravity, double verticalDrag, double airDrag, double groundFriction,
                      double movementSpeed, double groundAcceleration, double airAcceleration,
                      double sprintMultiplier, double sneakMultiplier, double jumpVelocity,
                      double jumpBoostPerLevel, double waterSpeedMultiplier, double waterVerticalDrag,
                      double waterJumpAcceleration, double climbHorizontalLimit, double climbVerticalLimit) {
            this(gravity, verticalDrag, airDrag, groundFriction, movementSpeed, groundAcceleration,
                    airAcceleration, sprintMultiplier, sneakMultiplier, jumpVelocity, jumpBoostPerLevel,
                    waterSpeedMultiplier, waterVerticalDrag, waterVerticalDrag, waterJumpAcceleration,
                    climbHorizontalLimit, climbVerticalLimit);
        }

        public Config(double gravity, double verticalDrag, double airDrag, double groundFriction,
                      double movementSpeed, double groundAcceleration, double airAcceleration,
                      double sprintMultiplier, double sneakMultiplier, double jumpVelocity,
                      double jumpBoostPerLevel, double waterSpeedMultiplier, double waterHorizontalDrag,
                      double waterVerticalDrag, double waterJumpAcceleration,
                      double climbHorizontalLimit, double climbVerticalLimit) {
            this.gravity = gravity; this.verticalDrag = verticalDrag; this.airDrag = airDrag;
            this.groundFriction = groundFriction; this.movementSpeed = movementSpeed;
            this.groundAcceleration = groundAcceleration; this.airAcceleration = airAcceleration;
            this.sprintMultiplier = sprintMultiplier; this.sneakMultiplier = sneakMultiplier;
            this.jumpVelocity = jumpVelocity; this.jumpBoostPerLevel = jumpBoostPerLevel;
            this.waterSpeedMultiplier = waterSpeedMultiplier; this.waterHorizontalDrag = waterHorizontalDrag;
            this.waterVerticalDrag = waterVerticalDrag;
            this.waterJumpAcceleration = waterJumpAcceleration;
            this.climbHorizontalLimit = climbHorizontalLimit; this.climbVerticalLimit = climbVerticalLimit;
        }

        public static Config baseline() {
            return new Config(0.08D, 0.98D, 0.91D, 0.91D, 0.1D, 1.0D, 0.02D,
                    1.3D, 0.3D, 0.42D, 0.1D, 0.2D, 0.8D, 0.04D, 0.15D, 0.2D);
        }

        private boolean isValid() {
            double[] values = { gravity, verticalDrag, airDrag, groundFriction, movementSpeed,
                    groundAcceleration, airAcceleration, sprintMultiplier, sneakMultiplier, jumpVelocity,
                    jumpBoostPerLevel, waterSpeedMultiplier, waterHorizontalDrag, waterVerticalDrag, waterJumpAcceleration,
                    climbHorizontalLimit, climbVerticalLimit };
            for (double value : values) if (!Double.isFinite(value) || value < 0.0D || value > 10.0D) return false;
            return true;
        }
    }
}
