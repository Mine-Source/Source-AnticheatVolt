package com.sourcevolt.anticheatvolt.common.inventories.holders.players;

import com.sourcevolt.anticheatvolt.api.entity.OfflinePlayer;
import com.sourcevolt.anticheatvolt.api.inventory.VoltHolder;

public class WarnHolder extends VoltHolder {
	
	private final OfflinePlayer cible;
	
	public WarnHolder(OfflinePlayer cible) {
		this.cible = cible;
	}

	public OfflinePlayer getCible() {
		return cible;
	}
}
