package com.sourcevolt.anticheatvolt.common.inventories.holders.players;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.inventory.NegativityHolder;

public class ActivedCheatHolder extends NegativityHolder {

	private final Player cible;
	
	public ActivedCheatHolder(Player cible) {
		this.cible = cible;
	}

	public Player getCible() {
		return cible;
	}
	
}
