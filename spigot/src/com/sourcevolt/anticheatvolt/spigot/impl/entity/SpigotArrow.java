package com.sourcevolt.anticheatvolt.spigot.impl.entity;

import com.sourcevolt.anticheatvolt.api.entity.Arrow;
import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.api.entity.EntityType;

public class SpigotArrow extends SpigotEntity<org.bukkit.entity.Arrow> implements Arrow {

	public SpigotArrow(org.bukkit.entity.Arrow arrow) {
		super(arrow);
	}
	
	@Override
	public Entity getShooter() {
		return SpigotEntityManager.getProjectile(entity.getShooter());
	}

	@Override
	public EntityType getType() {
		return EntityType.ARROW;
	}
}
