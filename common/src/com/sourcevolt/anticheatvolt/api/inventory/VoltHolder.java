package com.sourcevolt.anticheatvolt.api.inventory;

public abstract class VoltHolder extends InventoryHolder {

	@Override
	public VoltHolder getBasicHolder() {
		return this;
	}
}
