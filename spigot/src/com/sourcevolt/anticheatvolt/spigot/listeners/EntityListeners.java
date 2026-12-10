package com.sourcevolt.anticheatvolt.spigot.listeners;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.entity.Player;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import io.papermc.paper.event.entity.EntityMoveEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;

import com.sourcevolt.anticheatvolt.api.events.EventManager;
import com.sourcevolt.anticheatvolt.spigot.impl.entity.SpigotEntityManager;

public class EntityListeners implements Listener {

	@EventHandler
	public void onEntityShoot(EntityShootBowEvent e) {
		EventManager.callEvent(new com.sourcevolt.anticheatvolt.api.events.entity.EntityShootBowEvent(SpigotEntityManager.getEntity(e.getEntity())));
	}

	@EventHandler
	public void onProjectileHit(ProjectileHitEvent e) {
		EventManager.callEvent(new com.sourcevolt.anticheatvolt.api.events.entity.ProjectileHitEvent(SpigotEntityManager.getEntity(e.getEntity())));
	}

	@EventHandler
	public void onEntityDismount(EntityDismountEvent e) {
		EventManager.callEvent(new com.sourcevolt.anticheatvolt.api.events.entity.EntityDismountEvent(SpigotEntityManager.getEntity(e.getEntity()), SpigotEntityManager.getEntity(e.getDismounted())));
	}
	@EventHandler
	public void onEntityMove(EntityMoveEvent e) {
		if (e.getEntity() instanceof Player || e.getTo() == null) return;
		recordEntityState(e.getEntity(), e.getTo(), false);
	}

	@EventHandler
	public void onEntityTeleport(EntityTeleportEvent e) {
		if (e.getEntity() instanceof Player || e.getTo() == null) return;
		// Retire the entity from viewers in the source world before publishing
		// its destination state to viewers in the target world.
		if (e.getFrom() != null) recordEntityState(e.getEntity(), e.getFrom(), true);
		recordEntityState(e.getEntity(), e.getTo(), false);
	}

	@EventHandler
	public void onEntitySpawn(EntitySpawnEvent e) {
		if (e.getEntity() instanceof Player) return;
		recordEntityState(e.getEntity(), e.getLocation(), false);
	}

	@EventHandler
	public void onEntityDeath(EntityDeathEvent e) {
		if (e.getEntity() instanceof Player) return;
		recordEntityState(e.getEntity(), e.getEntity().getLocation(), true);
	}

	private void recordEntityState(org.bukkit.entity.Entity entity, Location target, boolean removed) {
		if (entity.hasMetadata("NPC")) return;
		org.bukkit.World world = target.getWorld();
		if (world == null) return;
		org.bukkit.Location current = entity.getLocation();
		org.bukkit.util.BoundingBox bounds = entity.getBoundingBox().clone().shift(
				target.getX() - current.getX(), target.getY() - current.getY(), target.getZ() - current.getZ());
		long timestamp = System.nanoTime();
		for (Player viewer : Bukkit.getOnlinePlayers()) {
			if (viewer.hasMetadata("NPC") || viewer.getWorld() != world
					|| viewer.getLocation().distanceSquared(target) > 1024.0D) continue;
			com.sourcevolt.anticheatvolt.api.entity.Player wrapped = SpigotEntityManager.getPlayer(viewer);
			if (wrapped == null || wrapped.getWorld() == null) continue;
			wrapped.getWorld().getReplicationHistory().recordEntity(
					entity.getEntityId(), entity.getUniqueId(), world.getName(), entity.getType().name(),
					target.getX(), target.getY(), target.getZ(), target.getYaw(), target.getPitch(),
					bounds.getMinX(), bounds.getMinY(), bounds.getMinZ(),
					bounds.getMaxX(), bounds.getMaxY(), bounds.getMaxZ(), removed, timestamp);
		}
	}

}
