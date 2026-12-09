package com.sourcevolt.anticheatvolt.common.inventories.hook.mod;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.inventory.InventoryClickEvent;
import com.sourcevolt.anticheatvolt.api.events.inventory.InventoryCloseEvent;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory;
import com.sourcevolt.anticheatvolt.api.inventory.Inventory;
import com.sourcevolt.anticheatvolt.api.item.ItemBuilder;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.common.inventories.holders.mod.FreezeHolder;
import com.sourcevolt.anticheatvolt.universal.Messages;

public class FreezeInventory extends AbstractInventory<FreezeHolder> {

	public FreezeInventory() {
		super(NegativityInventory.FREEZE, FreezeHolder.class);
	}

	@Override
	public void openInventory(Player p, Object... args) {
		Inventory inv = Inventory.createInventory(Inventory.NAME_FREEZE_MENU, 9, new FreezeHolder());
		inv.set(4, ItemBuilder.Builder(Materials.PAPER).displayName(Messages.getMessage(p, "inventory.mod.you_are_freeze")).build());
		p.openInventory(inv);
	}
	
	@Override
	public void closeInventory(Player p, InventoryCloseEvent e) {
		if(NegativityPlayer.getCached(p.getUniqueId()).isFreeze)
			openInventory(p);
	}

	@Override
	public void manageInventory(InventoryClickEvent e, Material m, Player p, FreezeHolder nh) {
		
	}

}
