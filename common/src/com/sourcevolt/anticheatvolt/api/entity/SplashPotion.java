package com.sourcevolt.anticheatvolt.api.entity;

import java.util.List;

import com.sourcevolt.anticheatvolt.api.potion.PotionEffect;

public interface SplashPotion extends Entity {

	List<PotionEffect> getEffects();
	
	@Override
	default EntityType getType() {
		return EntityType.SPLASH_POTION;
	}
}
