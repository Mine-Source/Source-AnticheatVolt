package com.sourcevolt.anticheatvolt.common.inventories.holders.admin.warn;

import java.util.HashMap;

import com.sourcevolt.anticheatvolt.api.inventory.NegativityHolder;

public class WarnProcessorManagerHolder extends NegativityHolder {

	private final HashMap<Integer, String> processors = new HashMap<>();
	
	public void addItem(int slot, String proc) {
		processors.put(slot, proc);
	}
	
	public String getBySlot(int slot) {
		return processors.get(slot);
	}
	
	@Override
	public NegativityHolder getBasicHolder() {
		return this;
	}
}
