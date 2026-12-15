package com.sourcevolt.anticheatvolt.common.inventories.holders.admin.ban;

import java.util.HashMap;

import com.sourcevolt.anticheatvolt.api.inventory.VoltHolder;

public class BanProcessorManagerHolder extends VoltHolder {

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
