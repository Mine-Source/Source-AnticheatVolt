package com.sourcevolt.anticheatvolt.common.inventories.hook.players;

import java.util.List;

import com.sourcevolt.anticheatvolt.api.colors.ChatColor;
import com.sourcevolt.anticheatvolt.api.entity.OfflinePlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.inventory.InventoryClickEvent;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory;
import com.sourcevolt.anticheatvolt.api.inventory.Inventory;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.common.inventories.holders.players.BanHolder;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Sanction;
import com.sourcevolt.anticheatvolt.universal.ban.BanManager;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class BanInventory extends AbstractInventory<BanHolder> {
	
	public BanInventory() {
		super(SourceAnticheatVoltInventory.BAN, BanHolder.class);
	}

	@Override
	public void openInventory(Player p, Object... args) {
		OfflinePlayer cible = (OfflinePlayer) args[0];
		List<Sanction> sanctions = BanManager.getSanctions();
		Inventory inv = Inventory.createInventory("Ban", UniversalUtils.getMultipleOf(Sanction.getMaxSlot(sanctions) + 1, 9, 1, 54), new BanHolder(cible));
		sanctions.stream().filter((b) -> b.hasPermission(p)).forEach((ban) -> {
			inv.set(ban.getSlot(), ban.getItem(cible));
		});
		inv.set(inv.getSize() - 1, Inventory.getCloseItem(p));
		p.openInventory(inv);
	}

	@Override
	public void manageInventory(InventoryClickEvent e, Material m, Player p, BanHolder nh) {
		BanManager.getSanctions().stream().forEach((ban) -> {
			if(ban.hasPermission(p) && ban.getSlot() == e.getSlot()) {
				p.closeInventory();
				OfflinePlayer cible = nh.getCible();
				Adapter.getAdapter().runConsoleCommand(ban.getCommand().replaceAll("%name%", cible.getName()));
				p.sendMessage(ChatColor.color(ban.getMessage().replaceAll("%name%", cible.getName()).replaceAll("%reason%", ban.getName())));
			}
		});
	}
}
