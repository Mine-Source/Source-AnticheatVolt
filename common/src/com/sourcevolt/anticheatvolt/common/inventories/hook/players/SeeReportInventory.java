package com.sourcevolt.anticheatvolt.common.inventories.hook.players;

import java.util.List;

import com.sourcevolt.anticheatvolt.api.colors.ChatColor;
import com.sourcevolt.anticheatvolt.api.entity.OfflinePlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.inventory.InventoryClickEvent;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory;
import com.sourcevolt.anticheatvolt.api.inventory.Inventory;
import com.sourcevolt.anticheatvolt.api.inventory.InventoryManager;
import com.sourcevolt.anticheatvolt.api.item.ItemBuilder;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.common.inventories.holders.players.SeeReportHolder;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.account.VoltAccount;
import com.sourcevolt.anticheatvolt.universal.report.Report;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class SeeReportInventory extends AbstractInventory<SeeReportHolder> {
	
	public SeeReportInventory() {
		super(SourceAnticheatVoltInventory.SEE_REPORT, SeeReportHolder.class);
	}
	
	@Override
	public void openInventory(Player p, Object... args) {
		OfflinePlayer cible = (OfflinePlayer) args[0];
		VoltAccount na = VoltAccount.get(cible.getUniqueId());
		List<Report> reports = na.getReports();
		int page = (args.length == 1 ? 0 : (int) args[1]);
		if(page < 0)
			page = 0;
		Inventory inv = Inventory.createInventory("Reports", UniversalUtils.getMultipleOf(reports.size() + 9, 9, 1, 54), new SeeReportHolder(cible, page));
		for(int i = 0; i < 9; i++) inv.set(i, ItemBuilder.Builder(Materials.GRAY_STAINED_GLASS_PANE).build());
		inv.set(0, ItemBuilder.getSkullItem(cible, p));
		inv.set(7, Inventory.getBackItem(p));
		inv.set(8, Inventory.getCloseItem(p));
		
		int limit = 45;
		int offset = limit * page;
		int max = reports.size() > (offset + limit) ? (offset + limit) : reports.size() + offset;
		int slot = 9;
		for(int i = offset; i < max; i++) {
			if(reports.size() <= i)
				continue;
			Report r = reports.get(i);
			inv.set(slot++, ItemBuilder.Builder(Materials.APPLE).displayName(ChatColor.YELLOW + Adapter.getAdapter().getOfflinePlayer(r.getReportedBy()).getName())
					.lore(ChatColor.GRAY + r.getReason()).build());
		}
		if(page > 0)
			inv.set(3, ItemBuilder.Builder(Materials.ARROW).displayName(Messages.getMessage(p, "inventory.page", "%id%", page)).build());
		if(reports.size() > max)
			inv.set(5, ItemBuilder.Builder(Materials.ARROW).displayName(Messages.getMessage(p, "inventory.page", "%id%", page + 2)).build());
		p.openInventory(inv);
	}

	@Override
	public void manageInventory(InventoryClickEvent e, Material m, Player p, SeeReportHolder nh) {
		if(m.equals(Materials.ARROW)) {
			int slot = e.getSlot();
			if(slot == 7) {
				if(nh.getCible() instanceof Player)
					InventoryManager.open(SourceAnticheatVoltInventory.GLOBAL_PLAYER, p, nh.getCible());
				else
					InventoryManager.open(SourceAnticheatVoltInventory.GLOBAL_PLAYER_OFFLINE, p, nh.getCible());
			} else if(e.getSlot() == 3)
				openInventory(p, nh.getCible(), nh.getPage() - 1);
			else
				openInventory(p, nh.getCible(), nh.getPage() + 1);
		}
	}
}
