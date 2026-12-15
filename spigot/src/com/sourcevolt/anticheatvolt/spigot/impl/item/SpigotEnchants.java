package com.sourcevolt.anticheatvolt.spigot.impl.item;

import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;

public final class SpigotEnchants {

	private SpigotEnchants() {
	}

	public static Enchantment getEnchant(com.sourcevolt.anticheatvolt.api.item.Enchantment enchantment) {
		if (enchantment == null) {
			return null;
		}

		NamespacedKey key = NamespacedKey.fromString(enchantment.getId());
		return key == null ? null : Registry.ENCHANTMENT.get(key);
	}
}
