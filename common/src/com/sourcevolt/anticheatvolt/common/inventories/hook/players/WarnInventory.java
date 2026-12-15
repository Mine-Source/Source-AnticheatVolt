package com.sourcevolt.anticheatvolt.common.inventories.hook.players;

import java.util.List;

import com.sourcevolt.anticheatvolt.api.colors.ChatColor;
import com.sourcevolt.anticheatvolt.api.entity.OfflinePlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.inventory.InventoryClickEvent;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory;
import com.sourcevolt.anticheatvolt.api.inventory.Inventory;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.common.inventories.holders.players.WarnHolder;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Sanction;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;
import com.sourcevolt.anticheatvolt.universal.warn.WarnManager;

public class WarnInventory extends AbstractInventory<WarnHolder> {
	
	public WarnInventory() {
		super(SourceAnticheatVoltInventory.WARN, WarnHolder.class);
	}

	@Override
	public void openInventory(Player p, Object... args) {
		OfflinePlayer cible = (OfflinePlayer) args[0];
		List<Sanction> sanctions = WarnManager.getSanctions();
		Inventory inv = Inventory.createInventory("Warn", UniversalUtils.getMultipleOf(Sanction.getMaxSlot(sanctions) + 1, 9, 1, 54), new WarnHolder(cible));
		sanctions.stream().filter((b) -> b.hasPermission(p)).forEach((ban) -> {
			inv.set(ban.getSlot(), ban.getItem(cible));
		});
		inv.set(inv.getSize() - 1, Inventory.getCloseItem(p));
		p.openInventory(inv);
	}

	@Override
	public void manageInventory(InventoryClickEvent e, Material m, Player p, WarnHolder nh) {
		WarnManager.getSanctions().stream().forEach((warn) -> {
			if(warn.hasPermission(p) && warn.getSlot() == e.getSlot()) {
				p.closeInventory();
				OfflinePlayer cible = nh.getCible();
				Adapter.getAdapter().runConsoleCommand(warn.getCommand().replace("%name%", cible.getName()));
				p.sendMessage(ChatColor.color(warn.getMessage().replace("%name%", cible.getName()).replace("%reason%", warn.getName())));
			}
		});
	}
}
