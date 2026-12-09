package com.sourcevolt.anticheatvolt.spigot.impl.entity;

import java.util.List;
import java.util.stream.Collectors;

import org.bukkit.entity.ThrownPotion;

import com.sourcevolt.anticheatvolt.api.entity.SplashPotion;
import com.sourcevolt.anticheatvolt.api.potion.PotionEffect;
import com.sourcevolt.anticheatvolt.api.potion.PotionEffectType;

public class SpigotSplashPotion extends SpigotEntity<ThrownPotion> implements SplashPotion {

	public SpigotSplashPotion(ThrownPotion po) {
		super(po);
	}

	@Override
	public List<PotionEffect> getEffects() {
		return entity.getEffects().stream()
				.map(pe -> new PotionEffect(PotionEffectType.fromName(pe.getType().getName()), pe.getDuration(),
						pe.getAmplifier()))
				.collect(Collectors.toList());
	}
}
