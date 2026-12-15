package com.sourcevolt.anticheatvolt.common.inventories.hook;

import java.util.ArrayList;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.colors.ChatColor;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.inventory.InventoryClickEvent;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory;
import com.sourcevolt.anticheatvolt.api.inventory.Inventory;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.yaml.Configuration;
import com.sourcevolt.anticheatvolt.common.commands.ReportCommand;
import com.sourcevolt.anticheatvolt.common.inventories.holders.ReportHolder;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Sanction;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class ReportInventory extends AbstractInventory<ReportHolder> {
	
	private final List<Sanction> sanctions = new ArrayList<>();
	
	public ReportInventory() {
		super(SourceAnticheatVoltInventory.REPORT, ReportHolder.class);
	}
	
	@Override
	public void load() {
		Configuration sanctionConfig = Adapter.getAdapter().getConfig().getSection("report");
		sanctionConfig.getKeys().forEach((key) -> sanctions.add(new Sanction(key, sanctionConfig.getSection(key))));
	}

	@Override
	public void openInventory(Player p, Object... args) {
		Player cible = (Player) args[0];
		Inventory inv = Inventory.createInventory("Report " + cible.getName(), UniversalUtils.getMultipleOf(Sanction.getMaxSlot(sanctions), 9, 1, 54), new ReportHolder(cible));
		sanctions.stream().filter((b) -> b.hasPermission(p)).forEach((r) -> {
			inv.set(r.getSlot(), r.getItem(cible));
		});
		inv.set(inv.getSize() - 1, Inventory.getCloseItem(p));
		p.openInventory(inv);
	}

	@Override
	public void manageInventory(InventoryClickEvent e, Material m, Player p, ReportHolder nh) {
		sanctions.stream().filter((ban) -> ban.hasPermission(p) && ban.getSlot() == e.getSlot()).forEach((report) -> {
			p.closeInventory();
			Player cible = nh.getCible();
			ReportCommand.report(p, cible, report.getName());
			if(!report.getMessage().isEmpty())
				p.sendMessage(ChatColor.color(report.getMessage().replaceAll("%name%", cible.getName()).replaceAll("%reason%", report.getName())));
		});
	}
}
