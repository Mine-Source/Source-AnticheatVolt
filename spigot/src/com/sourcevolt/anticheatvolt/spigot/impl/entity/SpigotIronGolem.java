package com.sourcevolt.anticheatvolt.spigot.impl.entity;

import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.api.entity.EntityType;
import com.sourcevolt.anticheatvolt.api.entity.IronGolem;

public class SpigotIronGolem extends SpigotEntity<org.bukkit.entity.IronGolem> implements IronGolem {

	public SpigotIronGolem(org.bukkit.entity.IronGolem golem) {
		super(golem);
	}

	@Override
	public EntityType getType() {
		return EntityType.IRON_GOLEM;
	}

	@Override
	public Entity getTarget() {
		return entity.getTarget() == null ? null : SpigotEntityManager.getEntity(entity.getTarget());
	}
}
