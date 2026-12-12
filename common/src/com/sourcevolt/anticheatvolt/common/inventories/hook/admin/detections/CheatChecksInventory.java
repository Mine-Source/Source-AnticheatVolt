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
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.common.inventories.holders.admin.detections.CheatChecksHolder;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class CheatChecksInventory extends AbstractInventory<CheatChecksHolder> {

	public CheatChecksInventory() {
		super(SourceAnticheatVoltInventory.CHEAT_CHECKS, CheatChecksHolder.class);
	}

	@Override
	public void openInventory(Player p, Object... args) {
		Cheat c = (Cheat) args[0];
		CheatChecksHolder holder = new CheatChecksHolder(c);
		Inventory inv = Inventory.createInventory(c.getName(), UniversalUtils.getMultipleOf(c.getChecks().size() + 3, 9, 1), holder);
		
		int slot = 0;
		for(Check check : c.getChecks()) {
			holder.add(slot, check);
			String name = String.valueOf(check.name().charAt(0)).toUpperCase() + check.name().substring(1);
			inv.set(slot++, ItemBuilder.Builder(c.getMaterial()).displayName(name).lore(ChatColor.GRAY + check.description()).enchantIf(Enchantment.UNBREAKING, 1, c.checkActive(check)).build());
		}
		
		inv.set(inv.getSize() - 2, Inventory.getBackItem(p));
		inv.set(inv.getSize() - 1, Inventory.getCloseItem(p));
		p.openInventory(inv);
	}

	@Override
	public void manageInventory(InventoryClickEvent e, Material m, Player p, CheatChecksHolder nh) {
		Cheat c = nh.getCheat();
		if (m.equals(Materials.ARROW)) {
			InventoryManager.open(SourceAnticheatVoltInventory.ONE_CHEAT, p, c);
			return;
		}
		Check check = nh.get(e.getSlot());
		if(check != null) {
			c.setCheckActive(check, !c.checkActive(check));
			c.saveConfig();
			openInventory(p, c);
		}
	}
}
