package com.sourcevolt.anticheatvolt.common.inventories.holders.admin;

import com.sourcevolt.anticheatvolt.api.inventory.NegativityHolder;

public class AdminHolder extends NegativityHolder {

	@Override
	public NegativityHolder getBasicHolder() {
		return this;
	}
}
