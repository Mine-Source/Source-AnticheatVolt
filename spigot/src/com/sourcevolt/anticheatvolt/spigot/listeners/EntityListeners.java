package com.sourcevolt.anticheatvolt.spigot.listeners;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.event.entity.EntityPoseChangeEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;

import com.sourcevolt.anticheatvolt.api.events.EventManager;
import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.spigot.impl.entity.SpigotEntityManager;
import com.sourcevolt.anticheatvolt.spigot.movement.PaperEntityReplication;

import io.papermc.paper.event.entity.EntityMoveEvent;
import io.papermc.paper.event.player.PlayerTrackEntityEvent;
import io.papermc.paper.event.player.PlayerUntrackEntityEvent;

public class EntityListeners implements Listener {

    @EventHandler
    public void onEntityShoot(EntityShootBowEvent e) {
        EventManager.callEvent(new com.sourcevolt.anticheatvolt.api.events.entity.EntityShootBowEvent(
                SpigotEntityManager.getEntity(e.getEntity())));
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent e) {
        EventManager.callEvent(new com.sourcevolt.anticheatvolt.api.events.entity.ProjectileHitEvent(
                SpigotEntityManager.getEntity(e.getEntity())));
    }

    @EventHandler
    public void onEntityDismount(EntityDismountEvent e) {
        EventManager.callEvent(new com.sourcevolt.anticheatvolt.api.events.entity.EntityDismountEvent(
                SpigotEntityManager.getEntity(e.getEntity()), SpigotEntityManager.getEntity(e.getDismounted())));
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityMove(EntityMoveEvent e) {
        if (e.getEntity() instanceof Player || e.getTo() == null) return;
        PaperEntityReplication.record(e.getEntity(), e.getTo(), false);
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityTeleport(EntityTeleportEvent e) {
        if (e.getEntity() instanceof Player || e.getTo() == null) return;
        if (e.getFrom() != null) PaperEntityReplication.record(e.getEntity(), e.getFrom(), true);
        PaperEntityReplication.record(e.getEntity(), e.getTo(), false);
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntitySpawn(EntitySpawnEvent e) {
        if (e.getEntity() instanceof Player) return;
        PaperEntityReplication.record(e.getEntity(), e.getLocation(), false);
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent e) {
        if (e.getEntity() instanceof Player) return;
        PaperEntityReplication.record(e.getEntity(), e.getEntity().getLocation(), true);
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityPoseChange(EntityPoseChangeEvent e) {
        if (e.getEntity() instanceof Player player) {
            VoltPlayer state = VoltPlayer.getCached(player.getUniqueId());
            if (state != null) {
                org.bukkit.Location location = player.getLocation();
                double eyeHeight = player.getEyeHeight();
                if (location.getWorld() != null
                        && Double.isFinite(location.getX()) && Double.isFinite(location.getY())
                        && Double.isFinite(location.getZ()) && Float.isFinite(location.getYaw())
                        && Float.isFinite(location.getPitch()) && Double.isFinite(eyeHeight)
                        && eyeHeight >= 0.0D && eyeHeight <= 3.0D) {
                    state.movementHistory.add(new com.sourcevolt.anticheatvolt.api.movement.MovementHistory.Frame(
                            state.getTicks(), System.nanoTime(), location.getWorld().getName(),
                            location.getX(), location.getY(), location.getZ(),
                            0.0D, 0.0D, 0.0D, location.getYaw(), location.getPitch(),
                            player.isOnGround(), false, eyeHeight));
                }
            }
        }
        PaperEntityReplication.record(e.getEntity(), e.getEntity().getLocation(), false);
    }

    @EventHandler
    public void onPlayerTrackEntity(PlayerTrackEntityEvent e) {
        PaperEntityReplication.record(e.getEntity(), e.getEntity().getLocation(), false, e.getPlayer());
    }

    @EventHandler
    public void onPlayerUntrackEntity(PlayerUntrackEntityEvent e) {
        PaperEntityReplication.record(e.getEntity(), e.getEntity().getLocation(), true, e.getPlayer());
    }
}
