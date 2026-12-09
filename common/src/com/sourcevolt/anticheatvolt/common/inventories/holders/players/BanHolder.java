package com.sourcevolt.anticheatvolt.common.inventories.holders.players;

import com.sourcevolt.anticheatvolt.api.entity.OfflinePlayer;
import com.sourcevolt.anticheatvolt.api.inventory.NegativityHolder;

public class BanHolder extends NegativityHolder {
	
	private final OfflinePlayer cible;
	
	public BanHolder(OfflinePlayer cible) {
		this.cible = cible;
	}

	public OfflinePlayer getCible() {
		return cible;
	}
}
