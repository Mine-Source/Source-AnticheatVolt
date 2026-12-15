package com.sourcevolt.anticheatvolt.common.inventories.hook.admin.detections;

import com.sourcevolt.anticheatvolt.api.colors.ChatColor;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.inventory.InventoryClickEvent;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory;
import com.sourcevolt.anticheatvolt.api.inventory.Inventory;
import com.sourcevolt.anticheatvolt.api.inventory.InventoryManager;
import com.sourcevolt.anticheatvolt.api.item.Enchantment;
import com.sourcevolt.anticheatvolt.api.item.ItemBuilder;
import com.sourcevolt.anticheatvolt.api.item.ItemFlag;
import com.sourcevolt.anticheatvolt.api.item.ItemStack;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.common.inventories.holders.admin.detections.SpecialManagerHolder;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.detections.Special;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class SpecialManagerInventory extends AbstractInventory<SpecialManagerHolder> {

	public SpecialManagerInventory() {
		super(SourceAnticheatVoltInventory.ADMIN_SPECIAL_MANAGER, SpecialManagerHolder.class);
	}
	
	@Override
	public void openInventory(Player p, Object... args){
		Inventory inv = Inventory.createInventory(Inventory.SPECIAL_MANAGER, UniversalUtils.getMultipleOf(Special.values().size() + 3, 9, 1, 54), new SpecialManagerHolder());
		int slot = 0;
		for(Special c : Special.values())
			if(c.getMaterial() != null)
				inv.set(slot++, getItem(c, p));

		inv.set(inv.getSize() - 2, ItemBuilder.Builder(Materials.ARROW).displayName(Messages.getMessage(p, "inventory.back")).build());
		inv.set(inv.getSize() - 1, Inventory.getCloseItem(p));
		p.openInventory(inv);
	}

	private ItemStack getItem(Special c, Player p) {
		ItemBuilder builder = ItemBuilder.Builder(c.getMaterial()).displayName(c.getName()).lore(ChatColor.GRAY
				+ "State: " + Messages.getMessage(p, "inventory.manager." + (c.isActive() ? "enabled" : "disabled")));
		if (c.isActive())
			builder.unsafeEnchant(Enchantment.UNBREAKING, 1).itemFlag(ItemFlag.HIDE_ENCHANTS);
		return builder.build();
	}

	@Override
	public void manageInventory(InventoryClickEvent e, Material m, Player p, SpecialManagerHolder nh) {
		if (m.equals(Materials.ARROW))
			InventoryManager.open(SourceAnticheatVoltInventory.ADMIN, p);
		else {
			UniversalUtils.getSpecialFromItem(m).ifPresent(s -> InventoryManager.open(SourceAnticheatVoltInventory.ONE_SPECIAL, p, s));
		}
	}
}
