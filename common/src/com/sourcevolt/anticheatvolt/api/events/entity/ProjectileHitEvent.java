package com.sourcevolt.anticheatvolt.api.events.entity;

import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.api.events.Event;

public class ProjectileHitEvent implements Event {
	
	private final Entity entity;
	
	public ProjectileHitEvent(Entity entity) {
		this.entity = entity;
	}

	public Entity getEntity() {
		return entity;
	}
}
