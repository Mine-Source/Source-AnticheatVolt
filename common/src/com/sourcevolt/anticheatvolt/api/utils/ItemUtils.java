package com.sourcevolt.anticheatvolt.api.utils;

import com.sourcevolt.anticheatvolt.api.item.Enchantment;
import com.sourcevolt.anticheatvolt.api.item.ItemStack;

public class ItemUtils {


	public static boolean hasDigSpeedEnchant(ItemStack item) {
		return item != null && item.getEnchantLevel(Enchantment.EFFICIENCY) > 2;
	}
}
