package com.sourcevolt.anticheatvolt.common.inventories.holders;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.inventory.VoltHolder;

public class ReportHolder extends VoltHolder {

	private final Player cible;
	
	public ReportHolder(Player cible) {
		this.cible = cible;
	}

	public Player getCible() {
		return cible;
	}
	
}
