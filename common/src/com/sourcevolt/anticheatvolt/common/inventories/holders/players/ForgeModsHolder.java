package com.sourcevolt.anticheatvolt.common.inventories.holders.players;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.inventory.VoltHolder;

public class ForgeModsHolder extends VoltHolder {

	private final Player cible;
	
	public ForgeModsHolder(Player cible) {
		this.cible = cible;
	}

	public Player getCible() {
		return cible;
	}
}
