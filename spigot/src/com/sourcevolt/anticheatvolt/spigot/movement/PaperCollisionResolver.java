package com.sourcevolt.anticheatvolt.spigot.movement;

import java.util.function.Predicate;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;

import com.sourcevolt.anticheatvolt.api.movement.MovementSimulator;

/**
 * Paper-native collision resolver. It asks the owning Player's collision
 * engine about hypothetical bounding boxes, covering block shapes, collidable
 * entities and the world border without loading chunks.
 *
 * <p>Invoke only on the owning player thread. Movement is swept in bounded
 * substeps and clipped in vanilla's Y/X/Z order. This is a collision primitive,
 * not a complete implementation of vanilla movement physics.</p>
 */
public final class PaperCollisionResolver implements MovementSimulator.CollisionResolver {
    private static final double MAX_SUBSTEP = 0.25D;
    private static final double PLAYER_STEP_HEIGHT = 0.6D;
    private static final double SUPPORT_PROBE_INSET = 0.02D;
    private static final double SUPPORT_PROBE_DEPTH = 0.02D;
    private static final double SUPPORT_PROBE_OVERLAP = 0.001D;
    private static final int MAX_SUBSTEPS = 64;
    private static final int BINARY_SEARCH_STEPS = 12;
    private final Player player;

    public PaperCollisionResolver(Player player) {
        if (player == null) throw new IllegalArgumentException("Player cannot be null");
        this.player = player;
    }

    @Override
    public MovementSimulator.CollisionResult resolve(MovementSimulator.Vec3 position,
            MovementSimulator.Vec3 requestedDelta, MovementSimulator.Environment environment) {
        if (!player.isValid() || player.isDead()) {
            return new MovementSimulator.CollisionResult(
                    new MovementSimulator.Vec3(0, 0, 0), true, true, true, false);
        }
        Location liveLocation = player.getLocation();
        BoundingBox live = player.getBoundingBox();
        BoundingBox moving = live.clone().shift(
                position.x - liveLocation.getX(),
                position.y - liveLocation.getY(),
                position.z - liveLocation.getZ());

        World world = player.getWorld();
        Predicate<BoundingBox> collides = box -> intersectsUnloadedChunk(world, box)
                || player.wouldCollideUsing(box);
        Predicate<BoundingBox> hasSupport = box -> !intersectsUnloadedChunk(world, box)
                && player.wouldCollideUsing(box);
        return resolveBoundingBox(moving, requestedDelta, environment.onGround, collides, hasSupport);
    }

    static MovementSimulator.CollisionResult resolveBoundingBox(BoundingBox start,
            MovementSimulator.Vec3 requestedDelta, boolean onGround,
            Predicate<BoundingBox> collides) {
        return resolveBoundingBox(start, requestedDelta, onGround, collides, collides);
    }

    static MovementSimulator.CollisionResult resolveBoundingBox(BoundingBox start,
            MovementSimulator.Vec3 requestedDelta, boolean onGround,
            Predicate<BoundingBox> collides, Predicate<BoundingBox> hasSupport) {
        if (start == null || requestedDelta == null || collides == null || hasSupport == null) {
            throw new IllegalArgumentException("Collision inputs cannot be null");
        }
        BoundingBox moving = start.clone();
        double dy = clipAxis(moving, requestedDelta.y, Axis.Y, collides);
        moving.shift(0, dy, 0);
        double dx = clipAxis(moving, requestedDelta.x, Axis.X, collides);
        moving.shift(dx, 0, 0);
        double dz = clipAxis(moving, requestedDelta.z, Axis.Z, collides);
        moving.shift(0, 0, dz);

        boolean collidedX = differs(dx, requestedDelta.x);
        boolean collidedY = differs(dy, requestedDelta.y);
        boolean collidedZ = differs(dz, requestedDelta.z);

        if (onGround && (collidedX || collidedZ)) {
            double stepUp = clipAxis(start, PLAYER_STEP_HEIGHT, Axis.Y, collides);
            if (stepUp > 1.0E-7D) {
                BoundingBox stepped = start.clone().shift(0, stepUp, 0);
                double stepX = clipAxis(stepped, requestedDelta.x, Axis.X, collides);
                stepped.shift(stepX, 0, 0);
                double stepZ = clipAxis(stepped, requestedDelta.z, Axis.Z, collides);
                stepped.shift(0, 0, stepZ);
                double stepDown = clipAxis(stepped, requestedDelta.y - stepUp, Axis.Y, collides);
                stepped.shift(0, stepDown, 0);
                double normalDistance = dx * dx + dz * dz;
                double stepDistance = stepX * stepX + stepZ * stepZ;
                if (stepDistance > normalDistance + 1.0E-9D) {
                    moving = stepped;
                    dx = stepX;
                    dy = stepUp + stepDown;
                    dz = stepZ;
                    collidedX = differs(stepX, requestedDelta.x);
                    collidedY = differs(stepUp, PLAYER_STEP_HEIGHT)
                            || differs(stepDown, requestedDelta.y - stepUp);
                    collidedZ = differs(stepZ, requestedDelta.z);
                }
            }
        }

        // Probe below the feet, not through the lower body. Inset the
        // horizontal footprint so a low side-wall overlap cannot masquerade
        // as support; retain a tiny vertical overlap with the floor surface.
        double insetX = Math.min(SUPPORT_PROBE_INSET, (moving.getMaxX() - moving.getMinX()) * 0.1D);
        double insetZ = Math.min(SUPPORT_PROBE_INSET, (moving.getMaxZ() - moving.getMinZ()) * 0.1D);
        double feetY = moving.getMinY();
        BoundingBox supportProbe = new BoundingBox(
                moving.getMinX() + insetX, feetY - SUPPORT_PROBE_DEPTH, moving.getMinZ() + insetZ,
                moving.getMaxX() - insetX, feetY + SUPPORT_PROBE_OVERLAP, moving.getMaxZ() - insetZ);
        boolean grounded = hasSupport.test(supportProbe);
        return new MovementSimulator.CollisionResult(
                new MovementSimulator.Vec3(dx, dy, dz),
                collidedX, collidedY, collidedZ, grounded);
    }

    static double clipAxis(BoundingBox moving, double amount, Axis axis,
            Predicate<BoundingBox> collisionProbe) {
        if (!Double.isFinite(amount)) throw new IllegalArgumentException("Movement delta must be finite");
        if (Math.abs(amount) < 1.0E-9D) return 0.0D;
        if (collisionProbe.test(moving.clone())) return 0.0D;

        int steps = Math.max(1, (int) Math.ceil(Math.abs(amount) / MAX_SUBSTEP));
        if (steps > MAX_SUBSTEPS) {
            throw new IllegalArgumentException("Movement sweep exceeds the safe Paper collision query distance");
        }
        double safe = 0.0D;
        for (int i = 1; i <= steps; i++) {
            double candidate = amount * i / steps;
            if (collisionProbe.test(shifted(moving, axis, candidate))) {
                double low = safe;
                double high = candidate;
                for (int iteration = 0; iteration < BINARY_SEARCH_STEPS; iteration++) {
                    double middle = (low + high) * 0.5D;
                    if (collisionProbe.test(shifted(moving, axis, middle))) high = middle;
                    else low = middle;
                }
                return low;
            }
            safe = candidate;
        }
        return amount;
    }

    private static BoundingBox shifted(BoundingBox box, Axis axis, double amount) {
        BoundingBox result = box.clone();
        switch (axis) {
            case X -> result.shift(amount, 0, 0);
            case Y -> result.shift(0, amount, 0);
            case Z -> result.shift(0, 0, amount);
        }
        return result;
    }

    private static boolean intersectsUnloadedChunk(World world, BoundingBox box) {
        int minChunkX = floor(box.getMinX()) >> 4;
        int minChunkZ = floor(box.getMinZ()) >> 4;
        int maxChunkX = floor(Math.nextDown(box.getMaxX())) >> 4;
        int maxChunkZ = floor(Math.nextDown(box.getMaxZ())) >> 4;
        long chunks = (long) (maxChunkX - minChunkX + 1) * (maxChunkZ - minChunkZ + 1);
        if (chunks <= 0L || chunks > 16L) return true;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (!world.isChunkLoaded(chunkX, chunkZ)) return true;
            }
        }
        return false;
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }

    private static boolean differs(double a, double b) {
        return Math.abs(a - b) > 1.0E-7D;
    }

    enum Axis { X, Y, Z }
}
