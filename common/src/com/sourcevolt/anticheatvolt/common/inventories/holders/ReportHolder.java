package com.sourcevolt.anticheatvolt.common.inventories.holders;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.inventory.NegativityHolder;

public class ReportHolder extends NegativityHolder {

	private final Player cible;
	
	public ReportHolder(Player cible) {
		this.cible = cible;
	}

	public Player getCible() {
		return cible;
	}
	
}
