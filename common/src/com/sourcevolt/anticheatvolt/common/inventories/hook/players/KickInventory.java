package com.sourcevolt.anticheatvolt.common.inventories.hook.players;

import java.util.ArrayList;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.colors.ChatColor;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.inventory.InventoryClickEvent;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory;
import com.sourcevolt.anticheatvolt.api.inventory.Inventory;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.yaml.Configuration;
import com.sourcevolt.anticheatvolt.common.inventories.holders.players.KickHolder;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Sanction;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class KickInventory extends AbstractInventory<KickHolder> {
	
	private final List<Sanction> sanctions = new ArrayList<>();
	
	public KickInventory() {
		super(SourceAnticheatVoltInventory.KICK, KickHolder.class);
	}
	
	@Override
	public void load() {
		Configuration sanctionConfig = Adapter.getAdapter().getConfig().getSection("kicks");
		sanctionConfig.getKeys().forEach((key) -> sanctions.add(new Sanction(key, sanctionConfig.getSection(key))));
	}

	@Override
	public void openInventory(Player p, Object... args) {
		Player cible = (Player) args[0];
		Inventory inv = Inventory.createInventory("Kick", UniversalUtils.getMultipleOf(Sanction.getMaxSlot(sanctions) + 2, 9, 1, 54), new KickHolder(cible));
		sanctions.stream().filter((b) -> b.hasPermission(p)).forEach((kick) -> {
			inv.set(kick.getSlot(), kick.getItem(cible));
		});
		inv.set(inv.getSize() - 1, Inventory.getCloseItem(p));
		p.openInventory(inv);
	}

	@Override
	public void manageInventory(InventoryClickEvent e, Material m, Player p, KickHolder nh) {
		sanctions.stream().filter((kick) -> kick.hasPermission(p) && kick.getSlot() == e.getSlot()).forEach((kick) -> {
			p.closeInventory();
			Player cible = nh.getCible();
			Adapter.getAdapter().runConsoleCommand(kick.getCommand().replaceAll("%name%", cible.getName()));
			p.sendMessage(ChatColor.color(kick.getMessage().replaceAll("%name%", cible.getName()).replaceAll("%reason%", kick.getName())));
		});
	}
}
