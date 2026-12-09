package com.sourcevolt.anticheatvolt.common.protocols;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.entity.EntityType;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.entity.ProjectileHitEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerRegainHealthEvent;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.potion.PotionEffect;
import com.sourcevolt.anticheatvolt.api.potion.PotionEffectType;
import com.sourcevolt.anticheatvolt.common.protocols.data.EmptyData;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.FlyingReason;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;

public class AntiPotion extends Cheat implements Listeners {

	public AntiPotion() {
		super(CheatKeys.ANTI_POTION, CheatCategory.COMBAT, Materials.POTION, EmptyData::new, CheatDescription.HEALTH);
	}

	@EventListener
	public void onRegen(PlayerRegainHealthEvent e) {
		Player p = e.getPlayer();
		NegativityPlayer np = NegativityPlayer.getNegativityPlayer(p);
		boolean hasPotion = false;
		for (PotionEffect pe : p.getActivePotionEffect())
			if (pe.getType().equals(PotionEffectType.POISON) || pe.getType().equals(PotionEffectType.BLINDNESS)
					|| pe.getType().equals(PotionEffectType.WITHER)
					|| pe.getType().equals(PotionEffectType.SLOW_MINING)
					|| pe.getType().equals(PotionEffectType.WEAKNESS)
					|| pe.getType().equals(PotionEffectType.NAUSEA)
					|| pe.getType().equals(PotionEffectType.HUNGER)){
				hasPotion = true;
				np.potionEffects.add(pe);
			}
		if (hasPotion)
			np.flyingReason = FlyingReason.POTION;
		else
			np.flyingReason = FlyingReason.REGEN;
	}
	
	@EventListener
	public void onProjectileHit(ProjectileHitEvent e) {
		if(!e.getEntity().getType().equals(EntityType.SPLASH_POTION))
			return;
		Location loc = e.getEntity().getLocation();
		for(Player p : Adapter.getAdapter().getOnlinePlayers()){
			if(loc.getWorld().equals(p.getLocation().getWorld()))
				if(loc.distance(p.getLocation()) < 9)
					NegativityPlayer.getNegativityPlayer(p).flyingReason = FlyingReason.POTION;
		}
	}
}
