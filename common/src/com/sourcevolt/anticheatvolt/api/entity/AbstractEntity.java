package com.sourcevolt.anticheatvolt.api.entity;

import com.sourcevolt.anticheatvolt.universal.utils.ChatUtils;

public abstract class AbstractEntity implements Entity {
	
	@Override
	public String getName() {
		return ChatUtils.capitalize(getType().name());
	}
	
	@Override
	public String toString() {
		return "Entity{id=" + getEntityId() + ",type=" + getType().name() + ",location=" + getLocation() + "}";
	}
}
