package com.sourcevolt.anticheatvolt.spigot.impl.inventory;

import com.sourcevolt.anticheatvolt.api.inventory.InventoryHolder;
import com.sourcevolt.anticheatvolt.api.inventory.PlatformHolder;

public class SpigotInventoryHolder extends InventoryHolder {

	private final org.bukkit.inventory.InventoryHolder holder;
	
	public SpigotInventoryHolder(org.bukkit.inventory.InventoryHolder holder) {
		this.holder = holder;
	}

	public org.bukkit.inventory.InventoryHolder getHolder() {
		return holder;
	}

	@Override
	public PlatformHolder getBasicHolder() {
		return null;
	}

}
