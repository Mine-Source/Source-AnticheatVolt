package com.sourcevolt.anticheatvolt.api.events.entity;

import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.api.events.Event;

public class EntityShootBowEvent implements Event {
	
	private final Entity et;
	
	public EntityShootBowEvent(Entity shoot) {
		this.et = shoot;
	}
	
	public Entity getEntity() {
		return et;
	}
}
