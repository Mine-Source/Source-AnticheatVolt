package com.sourcevolt.anticheatvolt.spigot.movement;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.VoxelShape;

import com.sourcevolt.anticheatvolt.api.movement.MovementSimulator;

/**
 * Paper-backed collision resolver using the server's block collision shapes.
 *
 * <p>Must be invoked on the owning player/entity scheduler. It never loads
 * chunks, caps the swept query volume, and clips movement in vanilla's
 * Y/X/Z order. This resolves block shapes, not entity collisions or every
 * special movement mechanic; callers must provide authoritative snapshots.</p>
 */
public final class PaperCollisionResolver implements MovementSimulator.CollisionResolver {

    private static final int MAX_SCANNED_BLOCKS = 4096;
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
        World world = player.getWorld();
        org.bukkit.Location liveLocation = player.getLocation();
        BoundingBox live = player.getBoundingBox();
        double offsetX = position.x - liveLocation.getX();
        double offsetY = position.y - liveLocation.getY();
        double offsetZ = position.z - liveLocation.getZ();
        BoundingBox moving = live.clone().shift(offsetX, offsetY, offsetZ);

        List<BoundingBox> obstacles = collectCollisionBoxes(world, moving, requestedDelta);
        double dy = clipY(moving, obstacles, requestedDelta.y);
        moving.shift(0, dy, 0);
        double dx = clipX(moving, obstacles, requestedDelta.x);
        moving.shift(dx, 0, 0);
        double dz = clipZ(moving, obstacles, requestedDelta.z);
        moving.shift(0, 0, dz);

        boolean collidedX = differs(dx, requestedDelta.x);
        boolean collidedY = differs(dy, requestedDelta.y);
        boolean collidedZ = differs(dz, requestedDelta.z);
        boolean onGround = collidedY && requestedDelta.y < 0.0D;
        return new MovementSimulator.CollisionResult(
                new MovementSimulator.Vec3(dx, dy, dz),
                collidedX, collidedY, collidedZ, onGround);
    }

    private List<BoundingBox> collectCollisionBoxes(World world, BoundingBox moving,
            MovementSimulator.Vec3 delta) {
        double minX = Math.min(moving.getMinX(), moving.getMinX() + delta.x);
        double minY = Math.min(moving.getMinY(), moving.getMinY() + delta.y);
        double minZ = Math.min(moving.getMinZ(), moving.getMinZ() + delta.z);
        double maxX = Math.max(moving.getMaxX(), moving.getMaxX() + delta.x);
        double maxY = Math.max(moving.getMaxY(), moving.getMaxY() + delta.y);
        double maxZ = Math.max(moving.getMaxZ(), moving.getMaxZ() + delta.z);

        int fromX = floor(minX) - 1, fromY = floor(minY) - 1, fromZ = floor(minZ) - 1;
        int toX = floor(maxX) + 1, toY = floor(maxY) + 1, toZ = floor(maxZ) + 1;
        long volume = (long) (toX - fromX + 1) * (toY - fromY + 1) * (toZ - fromZ + 1);
        if (volume <= 0 || volume > MAX_SCANNED_BLOCKS) {
            throw new IllegalArgumentException("Movement sweep exceeds the safe Paper collision query volume");
        }

        List<BoundingBox> result = new ArrayList<>();
        for (int x = fromX; x <= toX; x++) {
            for (int z = fromZ; z <= toZ; z++) {
                if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                    // Never synchronously load terrain during prediction.
                    throw new IllegalStateException("Collision query intersects an unloaded chunk");
                }
                for (int y = fromY; y <= toY; y++) {
                    if (y < world.getMinHeight() || y >= world.getMaxHeight()) continue;
                    Block block = world.getBlockAt(x, y, z);
                    VoxelShape shape = block.getCollisionShape();
                    if (shape == null || shape.getBoundingBoxes().isEmpty()) continue;
                    for (BoundingBox local : shape.getBoundingBoxes()) {
                        BoundingBox absolute = local.clone().shift(x, y, z);
                        if (absolute.overlaps(moving) || intersectsSwept(absolute, moving, delta)) {
                            result.add(absolute);
                        }
                    }
                }
            }
        }
        return result;
    }

    private static boolean intersectsSwept(BoundingBox obstacle, BoundingBox box,
            MovementSimulator.Vec3 delta) {
        BoundingBox swept = box.clone().expandDirectional(delta.x, delta.y, delta.z);
        return obstacle.overlaps(swept);
    }

    private static double clipY(BoundingBox box, List<BoundingBox> obstacles, double amount) {
        for (BoundingBox obstacle : obstacles) {
            if (!overlap(box.getMinX(), box.getMaxX(), obstacle.getMinX(), obstacle.getMaxX())
                    || !overlap(box.getMinZ(), box.getMaxZ(), obstacle.getMinZ(), obstacle.getMaxZ())) continue;
            if (amount > 0.0D && box.getMaxY() <= obstacle.getMinY()) {
                amount = Math.min(amount, obstacle.getMinY() - box.getMaxY());
            } else if (amount < 0.0D && box.getMinY() >= obstacle.getMaxY()) {
                amount = Math.max(amount, obstacle.getMaxY() - box.getMinY());
            }
        }
        return amount;
    }

    private static double clipX(BoundingBox box, List<BoundingBox> obstacles, double amount) {
        for (BoundingBox obstacle : obstacles) {
            if (!overlap(box.getMinY(), box.getMaxY(), obstacle.getMinY(), obstacle.getMaxY())
                    || !overlap(box.getMinZ(), box.getMaxZ(), obstacle.getMinZ(), obstacle.getMaxZ())) continue;
            if (amount > 0.0D && box.getMaxX() <= obstacle.getMinX()) {
                amount = Math.min(amount, obstacle.getMinX() - box.getMaxX());
            } else if (amount < 0.0D && box.getMinX() >= obstacle.getMaxX()) {
                amount = Math.max(amount, obstacle.getMaxX() - box.getMinX());
            }
        }
        return amount;
    }

    private static double clipZ(BoundingBox box, List<BoundingBox> obstacles, double amount) {
        for (BoundingBox obstacle : obstacles) {
            if (!overlap(box.getMinX(), box.getMaxX(), obstacle.getMinX(), obstacle.getMaxX())
                    || !overlap(box.getMinY(), box.getMaxY(), obstacle.getMinY(), obstacle.getMaxY())) continue;
            if (amount > 0.0D && box.getMaxZ() <= obstacle.getMinZ()) {
                amount = Math.min(amount, obstacle.getMinZ() - box.getMaxZ());
            } else if (amount < 0.0D && box.getMinZ() >= obstacle.getMaxZ()) {
                amount = Math.max(amount, obstacle.getMaxZ() - box.getMinZ());
            }
        }
        return amount;
    }

    private static boolean overlap(double minA, double maxA, double minB, double maxB) {
        return maxA > minB && minA < maxB;
    }

    private static boolean differs(double a, double b) {
        return Math.abs(a - b) > 1.0E-7D;
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
