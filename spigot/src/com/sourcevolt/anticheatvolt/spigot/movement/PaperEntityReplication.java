package com.sourcevolt.anticheatvolt.spigot.movement;

import java.util.Collection;
import java.util.Collections;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;

import com.sourcevolt.anticheatvolt.spigot.impl.entity.SpigotEntityManager;

/** Fans an entity snapshot out only to players who actually track that entity. */
public final class PaperEntityReplication {
    private PaperEntityReplication() {}

    public static void record(Entity entity, Location target, boolean removed) {
        if (entity == null || target == null) return;
        record(entity, target, removed, entity.getTrackedBy());
    }

    public static void record(Entity entity, Location target, boolean removed, Player viewer) {
        record(entity, target, removed, Collections.singleton(viewer));
    }

    private static void record(Entity entity, Location target, boolean removed, Collection<Player> viewers) {
        if (entity == null || target == null || target.getWorld() == null || viewers == null || viewers.isEmpty()) return;
        org.bukkit.World world = target.getWorld();
        Location current = entity.getLocation();
        BoundingBox bounds = entity.getBoundingBox().clone().shift(
                target.getX() - current.getX(), target.getY() - current.getY(), target.getZ() - current.getZ());
        long timestamp = System.nanoTime();
        for (Player viewer : viewers) {
            if (viewer == null || viewer == entity || viewer.hasMetadata("NPC") || viewer.getWorld() != world) continue;
            com.sourcevolt.anticheatvolt.api.entity.Player wrapped = SpigotEntityManager.getPlayer(viewer);
            if (wrapped == null || wrapped.getWorld() == null) continue;
            org.bukkit.util.Vector velocity = entity.getVelocity();
            wrapped.getWorld().getReplicationHistory().recordEntity(
                    entity.getEntityId(), entity.getUniqueId(), world.getName(), entity.getType().name(),
                    target.getX(), target.getY(), target.getZ(), target.getYaw(), target.getPitch(),
                    bounds.getMinX(), bounds.getMinY(), bounds.getMinZ(),
                    bounds.getMaxX(), bounds.getMaxY(), bounds.getMaxZ(),
                    velocity.getX(), velocity.getY(), velocity.getZ(), entity.isOnGround(),
                    removed, timestamp);
        }
    }
}
