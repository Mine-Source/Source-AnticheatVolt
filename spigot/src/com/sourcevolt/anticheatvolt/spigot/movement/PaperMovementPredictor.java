package com.sourcevolt.anticheatvolt.spigot.movement;

import org.bukkit.GameMode;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.movement.MovementCalibrationHistory;
import com.sourcevolt.anticheatvolt.api.movement.MovementSimulator;

/**
 * Paper 1.21.11 shadow adapter for the deterministic movement simulator.
 * Samples are calibration telemetry only and never trigger or raise VL.
 */
public final class PaperMovementPredictor {
    private PaperMovementPredictor() {}

    @SuppressWarnings("UnstableApiUsage")
    public static boolean sample(Player player, Location from, Location to, VoltPlayer state) {
        if (player == null || from == null || to == null || state == null
                || from.getWorld() == null || to.getWorld() != from.getWorld()
                || player.isDead() || player.isFlying() || player.isGliding()
                || player.isRiptiding() || player.isInsideVehicle()
                || player.isSwimming() || player.isInWater() || player.isInLava()
                || player.isInPowderedSnow() || player.isFrozen()
                || player.isClimbing() || player.hasActiveItem()
                || (player.getGameMode() != GameMode.SURVIVAL
                    && player.getGameMode() != GameMode.ADVENTURE)
                || player.hasPotionEffect(PotionEffectType.LEVITATION)
                || player.hasPotionEffect(PotionEffectType.SLOW_FALLING)) return false;

        long gameTick = player.getWorld().getGameTime();
        String worldName = from.getWorld().getName();
        if (!worldName.equals(state.lastMovementCalibrationWorld)) {
            state.movementCalibrationVelocityInitialized = false;
            state.lastMovementCalibrationGameTick = Long.MIN_VALUE;
        }
        if (state.lastMovementCalibrationGameTick == gameTick) return false;
        if (state.lastMovementCalibrationGameTick != Long.MIN_VALUE
                && gameTick - state.lastMovementCalibrationGameTick != 1L) {
            // A world change or missing movement tick breaks the one-step velocity
            // chain. Start a fresh trace instead of carrying stale momentum across it.
            state.movementCalibrationVelocityInitialized = false;
        }
        Input input = player.getCurrentInput();
        if (input == null) return false;
        Vector serverVelocity = player.getVelocity();
        if (serverVelocity == null) return false;

        int supportX = floor(from.getX());
        int supportY = floor(from.getY() - 0.01D);
        int supportZ = floor(from.getZ());
        if (!player.getWorld().isChunkLoaded(supportX >> 4, supportZ >> 4)
                || supportY < player.getWorld().getMinHeight()
                || supportY >= player.getWorld().getMaxHeight()) {
            return false;
        }
        Block support = player.getWorld().getBlockAt(supportX, supportY, supportZ);
        Material supportMaterial = support.getType();
        // These blocks apply movement modifiers or impulses that are not part
        // of this predictor's current input model. Exclude them from calibration
        // rather than teaching the baseline an incorrect vanilla expectation.
        if (supportMaterial == Material.SOUL_SAND || supportMaterial == Material.SOUL_SOIL
                || supportMaterial == Material.HONEY_BLOCK || supportMaterial == Material.SLIME_BLOCK
                || supportMaterial == Material.COBWEB || supportMaterial == Material.SWEET_BERRY_BUSH
                || supportMaterial == Material.BUBBLE_COLUMN) {
            return false;
        }
        double friction = Math.max(0.0D, Math.min(1.2D, supportMaterial.getSlipperiness()));

        // Use server-side collision support, not the client-reported on-ground movement bit.
        boolean onGround = PaperCollisionResolver.isGroundSupported(player);
        if (onGround && supportMaterial.isAir()) return false;
        // Water travel has additional vanilla inputs (swim state, depth
        // strider, dolphins grace and fluid flow) not represented by this
        // model. Such frames are excluded above rather than calibrated as air. 
        boolean inWater = false;
        double forward = (input.isForward() ? 1.0D : 0.0D) - (input.isBackward() ? 1.0D : 0.0D);
        // Minecraft's movement vector uses positive strafe for LEFT at yaw 0.
        // The Bukkit Input flags are named from the player's perspective.
        double strafe = (input.isLeft() ? 1.0D : 0.0D) - (input.isRight() ? 1.0D : 0.0D);
        boolean sprinting = player.isSprinting();
        boolean sneaking = player.isSneaking();
        int jumpBoost = -1;
        PotionEffect effect = player.getPotionEffect(PotionEffectType.JUMP_BOOST);
        if (effect != null) jumpBoost = effect.getAmplifier();

        MovementSimulator.Config base = MovementSimulator.Config.baseline();
        double movementSpeed = attributeValue(player, Attribute.MOVEMENT_SPEED, 0.1D);
        double sneakingSpeed = attributeValue(player, Attribute.SNEAKING_SPEED, base.sneakMultiplier);
        double gravity = attributeValue(player, Attribute.GRAVITY, base.gravity);
        double jumpStrength = attributeValue(player, Attribute.JUMP_STRENGTH, base.jumpVelocity);
        double stepHeight = attributeValue(player, Attribute.STEP_HEIGHT, 0.6D);
        // The effective movement-speed attribute already contains the server sprint modifier.
        // Applying another 1.3 multiplier would double-count sprint acceleration.
        MovementSimulator.Config config = new MovementSimulator.Config(
                gravity, base.verticalDrag, base.airDrag, base.groundFriction,
                movementSpeed, base.groundAcceleration, base.airAcceleration,
                1.0D, sneakingSpeed, jumpStrength, base.jumpBoostPerLevel,
                base.waterSpeedMultiplier, base.waterHorizontalDrag, base.waterVerticalDrag,
                base.waterJumpAcceleration, base.climbHorizontalLimit, base.climbVerticalLimit);

        double observedX = to.getX() - from.getX();
        double observedY = to.getY() - from.getY();
        double observedZ = to.getZ() - from.getZ();
        if (!Double.isFinite(observedX) || !Double.isFinite(observedY) || !Double.isFinite(observedZ)
                || observedX * observedX + observedY * observedY + observedZ * observedZ > 1.0D) {
            state.movementCalibrationVelocityInitialized = false;
            state.lastMovementCalibrationGameTick = gameTick;
            state.lastMovementCalibrationWorld = worldName;
            return false;
        }

        try {
            // Client-driven movement does not reliably populate Bukkit's entity
            // velocity. Reconstruct the next-tick velocity from the last observed
            // displacement after the previous tick's friction/drag.
            MovementSimulator.Vec3 initialVelocity = state.movementCalibrationVelocityInitialized
                    ? new MovementSimulator.Vec3(state.movementCalibrationVelocityX,
                            state.movementCalibrationVelocityY, state.movementCalibrationVelocityZ)
                    : new MovementSimulator.Vec3(serverVelocity.getX(), serverVelocity.getY(), serverVelocity.getZ());
            MovementSimulator.State current = new MovementSimulator.State(
                    new MovementSimulator.Vec3(from.getX(), from.getY(), from.getZ()),
                    initialVelocity, onGround, Math.max(0L, state.getTicks()));
            MovementSimulator.Input movementInput = new MovementSimulator.Input(
                    forward, strafe, to.getYaw(), input.isJump(), sprinting, sneaking, jumpBoost);
            MovementSimulator.Environment environment = new MovementSimulator.Environment(
                    onGround, inWater, false, friction);
            MovementSimulator.StepResult prediction = MovementSimulator.step(current, movementInput,
                    environment, config, new PaperCollisionResolver(player, stepHeight));

            state.movementCalibrationHistory.add(new MovementCalibrationHistory.Sample(
                    System.nanoTime(), worldName, supportMaterial.name(),
                    prediction.actualDelta.x, prediction.actualDelta.y, prediction.actualDelta.z,
                    observedX, observedY, observedZ, friction, forward, strafe,
                    onGround, inWater, false, sprinting, sneaking, input.isJump()));
            double horizontalDrag = onGround ? config.groundFriction * friction : config.airDrag;
            double nextVelocityX = prediction.collision.collidedX ? 0.0D : observedX * horizontalDrag;
            double nextVelocityZ = prediction.collision.collidedZ ? 0.0D : observedZ * horizontalDrag;
            double nextVelocityY;
            if (prediction.collision.onGround && observedY <= 0.0D) {
                nextVelocityY = 0.0D;
            } else if (prediction.collision.collidedY) {
                nextVelocityY = -config.gravity * config.verticalDrag;
            } else {
                nextVelocityY = (observedY - config.gravity) * config.verticalDrag;
            }
            state.movementCalibrationVelocityX = nextVelocityX;
            state.movementCalibrationVelocityY = nextVelocityY;
            state.movementCalibrationVelocityZ = nextVelocityZ;
            state.movementCalibrationVelocityInitialized = true;
            state.lastMovementCalibrationWorld = worldName;
            state.lastMovementCalibrationGameTick = gameTick;
            return true;
        } catch (IllegalArgumentException | IllegalStateException ignored) {
            // Invalid, unsupported or unloaded snapshots are omitted from calibration.
            state.movementCalibrationVelocityInitialized = false;
            return false;
        }
    }

    private static double attributeValue(Player player, Attribute attribute, double fallback) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return fallback;
        double value = instance.getValue();
        return Double.isFinite(value) && value >= 0.0D ? value : fallback;
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
