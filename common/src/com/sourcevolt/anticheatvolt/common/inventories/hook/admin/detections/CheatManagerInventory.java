package com.sourcevolt.anticheatvolt.common.inventories.hook.admin.detections;

import com.sourcevolt.anticheatvolt.api.colors.ChatColor;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.inventory.InventoryClickEvent;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory;
import com.sourcevolt.anticheatvolt.api.inventory.Inventory;
import com.sourcevolt.anticheatvolt.api.inventory.InventoryManager;
import com.sourcevolt.anticheatvolt.api.item.Enchantment;
import com.sourcevolt.anticheatvolt.api.item.ItemBuilder;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.common.inventories.holders.admin.detections.CheatManagerHolder;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class CheatManagerInventory extends AbstractInventory<CheatManagerHolder> {

	public CheatManagerInventory() {
		super(SourceAnticheatVoltInventory.ADMIN_CHEAT_MANAGER, CheatManagerHolder.class);
	}

	@Override
	public void openInventory(Player p, Object... args) {
		Inventory inv = Inventory.createInventory(Inventory.CHEAT_MANAGER,
				UniversalUtils.getMultipleOf(Cheat.values().size() + 3, 9, 1, 54), new CheatManagerHolder());
		int slot = 0;
		for (Cheat c : Cheat.values())
			if (c.getMaterial() != null)
				inv.set(slot++, ItemBuilder.Builder(c.getMaterial()).displayName(c.getName()).lore(ChatColor.GRAY
						+ "State: " + Messages.getMessage(p, "inventory.manager." + (c.isActive() ? "enabled" : "disabled"))).enchantIf(Enchantment.UNBREAKING, 1, c.isActive()).build());
		inv.set(inv.getSize() - 3,
				ItemBuilder.Builder(Materials.BONE).displayName("Multiple cheat").build());
		inv.set(inv.getSize() - 2,
				ItemBuilder.Builder(Materials.ARROW).displayName(Messages.getMessage(p, "inventory.back")).build());
		inv.set(inv.getSize() - 1, Inventory.getCloseItem(p));
		p.openInventory(inv);
	}
	
	@Override
	public void manageInventory(InventoryClickEvent e, Material m, Player p, CheatManagerHolder nh) {
		if (m.equals(Materials.ARROW))
			InventoryManager.open(SourceAnticheatVoltInventory.ADMIN, p);
		else if(m.equals(Materials.BONE))
			InventoryManager.open(SourceAnticheatVoltInventory.CHEAT_DESCRIPTION, p);
		else {
			UniversalUtils.getCheatFromItem(m)
					.ifPresent((c) -> InventoryManager.open(SourceAnticheatVoltInventory.ONE_CHEAT, p, c));
		}
	}
}
