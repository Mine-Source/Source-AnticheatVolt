package com.sourcevolt.anticheatvolt.common.inventories.hook.admin.detections;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.inventory.InventoryClickEvent;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory;
import com.sourcevolt.anticheatvolt.api.inventory.Inventory;
import com.sourcevolt.anticheatvolt.api.inventory.InventoryManager;
import com.sourcevolt.anticheatvolt.api.item.ItemBuilder;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.utils.InventoryUtils;
import com.sourcevolt.anticheatvolt.common.inventories.holders.admin.detections.OneSpecialHolder;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.detections.Special;

public class OneSpecialInventory extends AbstractInventory<OneSpecialHolder> {

	public OneSpecialInventory() {
		super(SourceAnticheatVoltInventory.ONE_SPECIAL, OneSpecialHolder.class);
	}

	@Override
	public void openInventory(Player p, Object... args){
		Special s = (Special) args[0];
		Inventory inv = Inventory.createInventory(s.getName(), 9, new OneSpecialHolder(s));
		InventoryUtils.fillInventory(inv, Inventory.EMPTY);
		inv.set(0, ItemBuilder.Builder(s.getMaterial()).displayName(s.getName()).build());
		actualizeInventory(p, s, inv);
		
		inv.set(7, ItemBuilder.Builder(Materials.ARROW).displayName(Messages.getMessage(p, "inventory.back")).build());
		inv.set(8, Inventory.getCloseItem(p));
		p.openInventory(inv);
	}
	
	@Override
	public void actualizeInventory(Player p, Object... args) {
		Special c = (Special) args[0];
		Inventory inv = (Inventory) args[1];
		inv.set(2, ItemBuilder.Builder(Materials.DIAMOND).displayName(Messages.getMessage(p, "inventory.manager.setActive", "%active%", Messages.getMessage(p, "inventory.manager." + (c.isActive() ? "enabled" : "disabled")))).build());
	}

	@Override
	public void manageInventory(InventoryClickEvent e, Material m, Player p, OneSpecialHolder nh) {
		if (m.equals(Materials.ARROW)) {
			InventoryManager.open(SourceAnticheatVoltInventory.ADMIN_SPECIAL_MANAGER, p, true);
			return;
		}
		Inventory inv = e.getClickedInventory();
		Special s = nh.getSpecial();
		if (m.equals(s.getMaterial()))
			return;
		if(m.equals(Materials.DIAMOND))
			s.setActive(!s.isActive());
		s.saveConfig();
		actualizeInventory(p, s, inv);
		p.updateInventory();
	}
}
