package com.sourcevolt.anticheatvolt.api.inventory;

public abstract class NegativityHolder extends InventoryHolder {

	@Override
	public NegativityHolder getBasicHolder() {
		return this;
	}
}
