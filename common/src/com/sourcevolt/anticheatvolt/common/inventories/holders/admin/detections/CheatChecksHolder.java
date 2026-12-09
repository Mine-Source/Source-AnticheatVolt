package com.sourcevolt.anticheatvolt.common.inventories.holders.admin.detections;

import java.util.HashMap;

import com.sourcevolt.anticheatvolt.api.inventory.NegativityHolder;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;

public class CheatChecksHolder extends NegativityHolder {

	private final Cheat cheat;
	private final HashMap<Integer, Check> checkPerSlot = new HashMap<>();
	
	public CheatChecksHolder(Cheat c) {
		this.cheat = c;
	}
	
	public Cheat getCheat() {
		return cheat;
	}
	
	public void add(int slot, Check c) {
		checkPerSlot.put(slot, c);
	}
	
	public Check get(int slot) {
		return checkPerSlot.get(slot);
	}
}
