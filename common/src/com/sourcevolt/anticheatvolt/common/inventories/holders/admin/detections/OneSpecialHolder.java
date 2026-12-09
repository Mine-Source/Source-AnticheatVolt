package com.sourcevolt.anticheatvolt.common.inventories.holders.admin.detections;

import com.sourcevolt.anticheatvolt.api.inventory.NegativityHolder;
import com.sourcevolt.anticheatvolt.universal.detections.Special;

public class OneSpecialHolder extends NegativityHolder {

	private final Special c;

	public OneSpecialHolder(Special c) {
		this.c = c;
	}

	public Special getSpecial() {
		return c;
	}
}
