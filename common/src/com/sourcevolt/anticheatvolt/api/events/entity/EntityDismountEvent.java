package com.sourcevolt.anticheatvolt.api.events.entity;

import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.api.events.Event;

public class EntityDismountEvent implements Event {
	
	private final Entity entity, dismounted;
	
	public EntityDismountEvent(Entity entity, Entity dismounted) {
		this.entity = entity;
		this.dismounted = dismounted;
	}
	
	public Entity getEntity() {
		return entity;
	}
	
	public Entity getDismounted() {
		return dismounted;
	}
}
