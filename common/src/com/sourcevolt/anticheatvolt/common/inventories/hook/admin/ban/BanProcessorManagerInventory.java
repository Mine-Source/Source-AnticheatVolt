package com.sourcevolt.anticheatvolt.common.inventories.hook.admin.ban;

import java.util.HashMap;
import java.util.Map.Entry;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.inventory.InventoryClickEvent;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory;
import com.sourcevolt.anticheatvolt.api.inventory.Inventory;
import com.sourcevolt.anticheatvolt.api.inventory.InventoryManager;
import com.sourcevolt.anticheatvolt.api.item.ItemBuilder;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.utils.InventoryUtils;
import com.sourcevolt.anticheatvolt.common.inventories.holders.admin.ban.BanProcessorManagerHolder;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.ban.BanManager;
import com.sourcevolt.anticheatvolt.universal.ban.processor.BanProcessor;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class BanProcessorManagerInventory extends AbstractInventory<BanProcessorManagerHolder> {

	public BanProcessorManagerInventory() {
		super(SourceAnticheatVoltInventory.BAN_PROCESSOR_MANAGER, BanProcessorManagerHolder.class);
	}

	@Override
	public void openInventory(Player p, Object... obj) {
		BanProcessorManagerHolder holder = new BanProcessorManagerHolder();
		Inventory inv = Inventory.createInventory(Inventory.BAN_MANAGER_MENU, UniversalUtils.getMultipleOf(BanManager.getProcessors().size() + 3, 9, 1, 54), holder);
		InventoryUtils.fillInventory(inv, Inventory.EMPTY);
		int slot = 0;
		for(Entry<String, BanProcessor> entries : new HashMap<>(BanManager.getProcessors()).entrySet()) {
			BanProcessor proc = entries.getValue();
			holder.addItem(slot, entries.getKey());
			inv.set(slot++, ItemBuilder.Builder(Materials.PAPER).displayName(proc.getName()).lore(proc.getDescription()).build());
		}

		inv.set(inv.getSize() - 3, ItemBuilder.Builder(Materials.PAPER).displayName(Messages.getMessage(p, "inventory.bans.select", "%name%", BanManager.getProcessorName())).lore(BanManager.getProcessorDescription()).build());
		inv.set(inv.getSize() - 2, ItemBuilder.Builder(Materials.ARROW).displayName(Messages.getMessage(p, "inventory.back")).build());
		inv.set(inv.getSize() - 1, Inventory.getCloseItem(p));
		p.openInventory(inv);
	}

	@Override
	public void manageInventory(InventoryClickEvent e, Material m, Player p, BanProcessorManagerHolder nh) {
		if(m.equals(Materials.ARROW)) {
			InventoryManager.open(SourceAnticheatVoltInventory.BAN_MANAGER, p);
		} else {
			String str = nh.getBySlot(e.getSlot());
			if(str != null) {
				BanManager.setProcessorId(str);
				openInventory(p);
			}
		}
	}
}
