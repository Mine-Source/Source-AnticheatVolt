package com.sourcevolt.anticheatvolt.api.utils;

import com.sourcevolt.anticheatvolt.api.inventory.Inventory;
import com.sourcevolt.anticheatvolt.api.item.ItemStack;

public class InventoryUtils {

	public static void fillInventory(Inventory inv, ItemStack item) {
		for (int i = 0; i < inv.getSize(); i++)
			if (inv.get(i) == null)
				inv.set(i, item);
	}
}
