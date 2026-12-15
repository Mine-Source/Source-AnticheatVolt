package com.sourcevolt.anticheatvolt.common.inventories.hook.admin.detections;

import java.util.List;
import java.util.stream.Collectors;

import com.sourcevolt.anticheatvolt.api.colors.ChatColor;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.inventory.InventoryClickEvent;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory;
import com.sourcevolt.anticheatvolt.api.inventory.Inventory;
import com.sourcevolt.anticheatvolt.api.inventory.InventoryManager;
import com.sourcevolt.anticheatvolt.api.item.ItemBuilder;
import com.sourcevolt.anticheatvolt.api.item.ItemFlag;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.common.inventories.holders.admin.detections.CheatDescriptionHolder;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat.CheatCategory;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat.CheatDescription;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class CheatDescriptionInventory extends AbstractInventory<CheatDescriptionHolder> {

	public CheatDescriptionInventory() {
		super(SourceAnticheatVoltInventory.CHEAT_DESCRIPTION, CheatDescriptionHolder.class);
	}

	@Override
	public void openInventory(Player p, Object... args) {
		CheatDescriptionHolder holder = new CheatDescriptionHolder();
		Inventory inv = Inventory.createInventory(Inventory.CHEAT_MANAGER,
				UniversalUtils.getMultipleOf(CheatDescription.values().length + 9, 9, 1, 54), holder);

		int slot = 0;
		for (CheatCategory cc : CheatCategory.values()) {
			holder.add(slot, cc);
			List<Cheat> cheats = getCheatWithCategory(cc);
			int enabledCheat = cheats.stream().filter(Cheat::isActive).collect(Collectors.toList()).size();
			inv.set(slot++, ItemBuilder.Builder(cc.getType()).displayName(cc.getName())
					.lore(ChatColor.GRAY + "Type: " + ChatColor.YELLOW + cc.name().toLowerCase(),
							ChatColor.GRAY + "Cheat enabled: " + ChatColor.YELLOW + enabledCheat + "/" + cheats.size())
					.itemFlag(ItemFlag.HIDE_ATTRIBUTES).enchantIf(enabledCheat > (cheats.size() / 2)).build());
		}
		slot = 9;
		for (CheatDescription cc : CheatDescription.values()) {
			holder.add(slot, cc);
			List<Cheat> cheats = getCheatWithDescription(cc);
			int enabledCheat = cheats.stream().filter(Cheat::isActive).collect(Collectors.toList()).size();
			inv.set(slot++, ItemBuilder.Builder(Materials.PAPER).displayName(cc.getName())
					.lore(ChatColor.GRAY + "Action: " + ChatColor.YELLOW + cc.getDescription(),
							ChatColor.GRAY + "Cheat enabled: " + ChatColor.YELLOW + enabledCheat + "/" + cheats.size())
					.enchantIf(enabledCheat > (cheats.size() / 2)).build());
		}

		inv.set(inv.getSize() - 2,
				ItemBuilder.Builder(Materials.ARROW).displayName(Messages.getMessage(p, "inventory.back")).build());
		inv.set(inv.getSize() - 1, Inventory.getCloseItem(p));
		p.openInventory(inv);
	}

	private List<Cheat> getCheatWithCategory(CheatCategory cc) {
		return Cheat.getCheatByKeys().values().stream().filter(c -> c.getCheatCategory().equals(cc))
				.collect(Collectors.toList());
	}

	private List<Cheat> getCheatWithDescription(CheatDescription cc) {
		return Cheat.getCheatByKeys().values().stream().filter(c -> c.hasOption(cc)).collect(Collectors.toList());
	}

	@Override
	public void manageInventory(InventoryClickEvent e, Material m, Player p, CheatDescriptionHolder nh) {
		if (m.equals(Materials.ARROW)) {
			InventoryManager.open(SourceAnticheatVoltInventory.ADMIN_CHEAT_MANAGER, p);
		} else {
			List<Cheat> cheats = null;
			CheatCategory cat = nh.getCategory(e.getSlot());
			if (cat != null) {
				cheats = getCheatWithCategory(cat);
			} else {
				CheatDescription cc = nh.getDescription(e.getSlot());
				if (cc != null) {
					cheats = getCheatWithDescription(cc);
				}
			}
			if (cheats == null)
				return;
			int enabledCheat = cheats.stream().filter(Cheat::isActive).collect(Collectors.toList()).size();
			boolean newVal = enabledCheat <= (cheats.size() / 2);
			cheats.forEach(c -> c.setActive(newVal));
			openInventory(p);
		}
	}

}
