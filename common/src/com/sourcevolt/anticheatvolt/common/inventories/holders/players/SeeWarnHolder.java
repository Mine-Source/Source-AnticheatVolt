package com.sourcevolt.anticheatvolt.common.inventories.holders.players;

import java.util.HashMap;

import com.sourcevolt.anticheatvolt.api.entity.OfflinePlayer;
import com.sourcevolt.anticheatvolt.api.inventory.NegativityHolder;
import com.sourcevolt.anticheatvolt.universal.warn.Warn;

public class SeeWarnHolder extends NegativityHolder {
	
	private final OfflinePlayer cible;
	private final int page;
	private final HashMap<Integer, Warn> warnPerSlot = new HashMap<>();
	
	public SeeWarnHolder(OfflinePlayer cible, int page) {
		this.cible = cible;
		this.page = page;
	}

	public OfflinePlayer getCible() {
		return cible;
	}
	
	public int getPage() {
		return page;
	}
	
	public void add(int i, Warn w) {
		warnPerSlot.put(i, w);
	}
	
	public Warn get(int slot) {
		return warnPerSlot.get(slot);
	}
}
