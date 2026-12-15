package com.sourcevolt.anticheatvolt.common.inventories.holders.players.offline;

import com.sourcevolt.anticheatvolt.api.entity.OfflinePlayer;
import com.sourcevolt.anticheatvolt.api.inventory.VoltHolder;

public class CheckMenuOfflineHolder extends VoltHolder {
	
	private final OfflinePlayer cible;
	
	public CheckMenuOfflineHolder(OfflinePlayer cible) {
		this.cible = cible;
	}

	public OfflinePlayer getCible() {
		return cible;
	}
}
