package com.sourcevolt.anticheatvolt.common.inventories.hook.admin;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.inventory.InventoryClickEvent;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory;
import com.sourcevolt.anticheatvolt.api.inventory.Inventory;
import com.sourcevolt.anticheatvolt.api.inventory.InventoryManager;
import com.sourcevolt.anticheatvolt.api.item.ItemBuilder;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.utils.InventoryUtils;
import com.sourcevolt.anticheatvolt.common.inventories.holders.admin.AdminHolder;
import com.sourcevolt.anticheatvolt.universal.Messages;

public class AdminInventory extends AbstractInventory<AdminHolder> {

	public AdminInventory() {
		super(SourceAnticheatVoltInventory.ADMIN, AdminHolder.class);
	}

	@Override
	public void openInventory(Player p, Object... obj) {
		Inventory inv = Inventory.createInventory(Inventory.ADMIN_MENU, 18, new AdminHolder());
		InventoryUtils.fillInventory(inv, Inventory.EMPTY);
		inv.set(8, Inventory.getCloseItem(p));

		inv.set(0, ItemBuilder.Builder(Materials.TNT).displayName(Messages.getMessage(p, "inventory.mod.cheat_manage")).build());
		inv.set(1, ItemBuilder.Builder(Materials.REDSTONE).displayName(Messages.getMessage(p, "inventory.mod.special_manage")).build());
		
		inv.set(9, ItemBuilder.Builder(Materials.COMPASS).displayName(Messages.getMessage(p, "inventory.warns.manage")).build());
		inv.set(10, ItemBuilder.Builder(Materials.ANVIL).displayName(Messages.getMessage(p, "inventory.bans.manage")).build());
		
		inv.set(13, ItemBuilder.Builder(Materials.BOOK).displayName(Messages.getMessage(p, "lang.edit")).build());
		inv.set(14, ItemBuilder.Builder(Materials.PAPER).displayName(Messages.getMessage(p, "inventory.alerts.shower.manage")).build());
		p.openInventory(inv);
	}

	@Override
	public void manageInventory(InventoryClickEvent e, Material m, Player p, AdminHolder nh) {
		if (m.equals(Materials.TNT))
			InventoryManager.open(SourceAnticheatVoltInventory.ADMIN_CHEAT_MANAGER, p);
		else if(m.equals(Materials.REDSTONE))
			InventoryManager.open(SourceAnticheatVoltInventory.ADMIN_SPECIAL_MANAGER, p);
		else if(m.equals(Materials.BOOK))
			InventoryManager.open(SourceAnticheatVoltInventory.ADMIN_LANG, p);
		else if (m.equals(Materials.PAPER))
			InventoryManager.open(SourceAnticheatVoltInventory.ADMIN_ALERT, p);
		else if (m.equals(Materials.COMPASS))
			InventoryManager.open(SourceAnticheatVoltInventory.WARN_MANAGER, p);
		else if (m.equals(Materials.ANVIL))
			InventoryManager.open(SourceAnticheatVoltInventory.BAN_MANAGER, p);
	}
}
