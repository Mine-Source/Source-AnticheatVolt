package com.sourcevolt.anticheatvolt.common.inventories.holders.admin.detections;

import com.sourcevolt.anticheatvolt.api.inventory.NegativityHolder;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;

public class OneCheatHolder extends NegativityHolder {

	private final Cheat c;

	public OneCheatHolder(Cheat c) {
		this.c = c;
	}

	public Cheat getCheat() {
		return c;
	}
}
