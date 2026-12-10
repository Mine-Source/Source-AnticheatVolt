package com.sourcevolt.anticheatvolt.common.inventories.holders.admin.warn;

import java.util.HashMap;

import com.sourcevolt.anticheatvolt.api.inventory.VoltHolder;

public class WarnProcessorManagerHolder extends VoltHolder {

	private final HashMap<Integer, String> processors = new HashMap<>();
	
	public void addItem(int slot, String proc) {
		processors.put(slot, proc);
	}
	
	public String getBySlot(int slot) {
		return processors.get(slot);
	}
	
	@Override
	public VoltHolder getBasicHolder() {
		return this;
	}
}
