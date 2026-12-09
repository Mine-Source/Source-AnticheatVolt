package com.sourcevolt.anticheatvolt.spigot.impl.entity;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;

import com.sourcevolt.anticheatvolt.api.entity.AbstractEntity;
import com.sourcevolt.anticheatvolt.api.entity.BoundingBox;
import com.sourcevolt.anticheatvolt.api.entity.EntityType;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.location.Vector;
import com.sourcevolt.anticheatvolt.api.location.World;
import com.sourcevolt.anticheatvolt.spigot.impl.location.SpigotLocation;
import com.sourcevolt.anticheatvolt.spigot.nms.SpigotVersionAdapter;

public class SpigotEntity<E extends Entity> extends AbstractEntity {

	protected final E entity;
	
	public SpigotEntity(E entity) {
		this.entity = entity;
	}

	@Override
	public boolean isOnGround() {
		return entity.isOnGround();
	}
	
	@Override
	public boolean isDead() {
		return entity.isDead();
	}

	@Override
	public boolean isOp() {
		return entity.isOp();
	}

	@Override
	public Location getLocation() {
		return SpigotLocation.toCommon(entity.getLocation());
	}
	
	@Override
	public World getWorld() {
		return World.getWorld(entity.getWorld().getName());
	}

	@Override
	public double getEyeHeight() {
		return entity.getHeight();
	}

	@Override
	public EntityType getType() {
		if(entity == null)
			return EntityType.UNKNOWN;
		return SpigotEntityManager.getEntityType(entity);
	}

	@Override
	public E getDefault() {
		return entity;
	}

	@Override
	public void sendMessage(String msg) {
		if(entity instanceof CommandSender)
			((CommandSender) entity).sendMessage(msg);
	}

	@Override
	public String getName() {
		return entity.getName();
	}
	
	@Override
	public Location getEyeLocation() {
		if(entity instanceof LivingEntity) {
			return SpigotLocation.toCommon(((LivingEntity) entity).getEyeLocation());
		}
		return null;
	}
	
	@Override
	public Vector getRotation() {
		org.bukkit.util.Vector vec = entity.getLocation().getDirection();
		return new Vector(vec.getX(), vec.getY(), vec.getZ());
	}
	
	@Override
	public int getEntityId() {
		return entity.getEntityId();
	}
	
	@Override
	public boolean isSameId(com.sourcevolt.anticheatvolt.api.entity.Entity other) {
		return getEntityId() == other.getEntityId() || entity.getUniqueId().equals(((Entity) other.getDefault()).getUniqueId());
	}
	
	@Override
	public BoundingBox getBoundingBox() {
		return SpigotVersionAdapter.getVersionAdapter().getBoundingBox(entity);
	}
}
