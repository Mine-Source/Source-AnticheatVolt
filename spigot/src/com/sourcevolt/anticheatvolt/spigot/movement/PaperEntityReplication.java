package com.sourcevolt.anticheatvolt.spigot.movement;

import java.util.Collection;
import java.util.Collections;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import com.sourcevolt.anticheatvolt.spigot.impl.entity.SpigotEntityManager;

/** Fans an entity snapshot out only to players who actually track that entity. */
public final class PaperEntityReplication {
    private PaperEntityReplication() {}

    public static void record(Entity entity, Location target, boolean removed) {
        if (entity == null) return;
        record(entity, target, removed, entity.getTrackedBy());
    }

    public static void record(Entity entity, Location target, boolean removed, Player viewer) {
        record(entity, target, removed, Collections.singleton(viewer));
    }

    private static void record(Entity entity, Location target, boolean removed, Collection<Player> viewers) {
        if (entity == null || viewers == null || viewers.isEmpty()) return;
        if (target == null || target.getWorld() == null || !finite(
                target.getX(), target.getY(), target.getZ(), target.getYaw(), target.getPitch())) {
            invalidate(entity, viewers);
            return;
        }

        Location current = entity.getLocation();
        if (current == null || current.getWorld() == null || !finite(
                current.getX(), current.getY(), current.getZ(), current.getYaw(), current.getPitch())) {
            invalidate(entity, viewers);
            return;
        }

        BoundingBox bounds;
        Vector velocity;
        try {
            bounds = entity.getBoundingBox().clone().shift(
                    target.getX() - current.getX(), target.getY() - current.getY(), target.getZ() - current.getZ());
            velocity = entity.getVelocity();
        } catch (RuntimeException invalidSnapshot) {
            invalidate(entity, viewers);
            return;
        }
        if (bounds == null || velocity == null || !finite(
                bounds.getMinX(), bounds.getMinY(), bounds.getMinZ(),
                bounds.getMaxX(), bounds.getMaxY(), bounds.getMaxZ(),
                velocity.getX(), velocity.getY(), velocity.getZ())) {
            invalidate(entity, viewers);
            return;
        }

        org.bukkit.World world = target.getWorld();
        long timestamp = System.nanoTime();
        for (Player viewer : viewers) {
            if (viewer == null || viewer == entity || viewer.hasMetadata("NPC") || viewer.getWorld() != world) continue;
            com.sourcevolt.anticheatvolt.api.entity.Player wrapped = SpigotEntityManager.getPlayer(viewer);
            if (wrapped == null || wrapped.getWorld() == null) continue;
            try {
                wrapped.getWorld().getReplicationHistory().recordEntity(
                        entity.getEntityId(), entity.getUniqueId(), world.getName(), entity.getType().name(),
                        target.getX(), target.getY(), target.getZ(), target.getYaw(), target.getPitch(),
                        bounds.getMinX(), bounds.getMinY(), bounds.getMinZ(),
                        bounds.getMaxX(), bounds.getMaxY(), bounds.getMaxZ(),
                        velocity.getX(), velocity.getY(), velocity.getZ(), entity.isOnGround(),
                        removed, timestamp);
            } catch (IllegalArgumentException invalidSnapshot) {
                wrapped.getWorld().getReplicationHistory().invalidateEntityHistory(entity.getEntityId());
            }
        }
    }

    private static void invalidate(Entity entity, Collection<Player> viewers) {
        for (Player viewer : viewers) {
            if (viewer == null || viewer == entity || viewer.hasMetadata("NPC")) continue;
            com.sourcevolt.anticheatvolt.api.entity.Player wrapped = SpigotEntityManager.getPlayer(viewer);
            if (wrapped != null && wrapped.getWorld() != null) {
                wrapped.getWorld().getReplicationHistory().invalidateEntityHistory(entity.getEntityId());
            }
        }
    }

    private static boolean finite(double... values) {
        for (double value : values) if (!Double.isFinite(value)) return false;
        return true;
    }
}
