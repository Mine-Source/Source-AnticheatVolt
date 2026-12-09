package com.sourcevolt.anticheatvolt.api.entity;

import java.util.UUID;

import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.location.World;

public interface OfflinePlayer extends Entity {

	UUID getUniqueId();
	
	boolean isOnline();
	
	boolean hasPlayedBefore();
	
	@Override
	default World getWorld() {
		return null;
	}
	
	@Override
	default boolean isDead() {
		return true;
	}
	
	@Override
	default boolean isOnGround() {
		return true;
	}
	
	@Override
	default Location getLocation() {
		return null;
	}
	
	@Override
	default EntityType getType() {
		return EntityType.PLAYER;
	}
	
	@Override
	default void sendMessage(String msg) {}
	
	@Override
	default BoundingBox getBoundingBox() {
		return null;
	}
	
	@Override
	default int getEntityId() {
		return 0;
	}
	
	@Override
	default double getEyeHeight() {
		return 0;
	}
}
