package com.sourcevolt.anticheatvolt.common.protocols;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerItemConsumeEvent;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.item.ItemStack;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.common.protocols.data.EmptyData;
import com.sourcevolt.anticheatvolt.universal.FlyingReason;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;

public class FastEat extends Cheat implements Listeners {
	
	public FastEat() {
		super(CheatKeys.FAST_EAT, CheatCategory.PLAYER, Materials.COOKED_BEEF, EmptyData::new, CheatDescription.HEALTH);
	}

	static Material getConsumedMaterial(ItemStack item) {
		return item == null ? null : item.getType();
	}

	@EventListener
	public void onItemConsume(PlayerItemConsumeEvent e) {
		NegativityPlayer np = NegativityPlayer.getNegativityPlayer(e.getPlayer());
		Material consumedMaterial = getConsumedMaterial(e.getItem());
		if (consumedMaterial == null) {
			np.eatMaterial = null;
			np.flyingReason = FlyingReason.REGEN;
			return;
		}
		np.flyingReason = FlyingReason.EAT;
		np.eatMaterial = consumedMaterial;
	}
}
