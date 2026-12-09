package com.sourcevolt.anticheatvolt.common.inventories.holders.players.offline;

import com.sourcevolt.anticheatvolt.api.entity.OfflinePlayer;
import com.sourcevolt.anticheatvolt.api.inventory.NegativityHolder;

public class AlertOfflineHolder extends NegativityHolder {

	private final OfflinePlayer cible;
	
	public AlertOfflineHolder(OfflinePlayer cible) {
		this.cible = cible;
	}

	public OfflinePlayer getCible() {
		return cible;
	}
	
}
