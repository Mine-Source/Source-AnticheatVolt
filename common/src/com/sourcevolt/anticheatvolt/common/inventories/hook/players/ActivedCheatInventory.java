package com.sourcevolt.anticheatvolt.common.inventories.hook.players;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.StringJoiner;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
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
import com.sourcevolt.anticheatvolt.api.protocols.CheckConditions;
import com.sourcevolt.anticheatvolt.common.inventories.holders.players.ActivedCheatHolder;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class ActivedCheatInventory extends AbstractInventory<ActivedCheatHolder> {

	public ActivedCheatInventory() {
		super(NegativityInventory.ACTIVED_CHEAT, ActivedCheatHolder.class);
	}
	
	@Override
	public void openInventory(Player p, Object... args) {
		Player cible = (Player) args[0];
		Inventory inv = Inventory.createInventory(Messages.getMessage(p, "inventory.detection.name_inv"), UniversalUtils.getMultipleOf(Cheat.getEnabledCheat().size() + 3, 9, 1, 54), new ActivedCheatHolder(cible));
		inv.set(inv.getSize() - 2, ItemBuilder.Builder(Materials.ARROW).displayName(Messages.getMessage(p, "inventory.back")).build());
		inv.set(inv.getSize() - 1, Inventory.getCloseItem(p));
		p.openInventory(inv);
		actualizeInventory(p, args);
	}
	
	@Override
	public void actualizeInventory(Player p, Object... args) {
		Player cible = (Player) args[0];
		Inventory inv = p.getOpenInventory();
		NegativityPlayer np = NegativityPlayer.getNegativityPlayer(cible);
		List<Cheat> active = new ArrayList<>(Cheat.getEnabledCheat());
		if (active.size() > 0) {
			int slot = 0;
			active.sort(Comparator.comparing(Cheat::getKey));
			for (Cheat c : active) {
				if (inv.getSize() > slot) {
					List<String> lore = new ArrayList<>();
					if(np.hasDetectionActive(c)) {
						lore.add("&aYou can be detected.");
						Cheat.getCheckManager().getCheckMethodForCheat(c).forEach((check) -> {
							if(c.checkActive(check.getCheck().name())) {
								StringJoiner sj = new StringJoiner(", ");
								for(CheckConditions condition : check.getCheck().conditions()) {
									if(!condition.check(p)) {
										sj.add(condition.getDisplayName());
									}
								}
								lore.add(ChatColor.GRAY + check.getCheck().name() + ": " + (sj.length() == 0 ? "&aActive." : "&cDisabled, Should " + sj.toString()));
							}
						});
						if(lore.size() == 1) { // no line added
							lore.add(ChatColor.YELLOW + "No check active or available.");
						}
					} else {
						lore.addAll(Arrays.asList("&cCannot be detected.", "&7Reason: &c" + np.getWhyDetectionNotActive(c)));
					}
					inv.set(slot++, ItemBuilder.Builder(c.getMaterial()).itemFlag(ItemFlag.HIDE_ATTRIBUTES).displayName(ChatColor.RESET + c.getName()).lore(lore).build());
				}
			}
		} else
			inv.set(4, ItemBuilder.Builder(Materials.REDSTONE_BLOCK).displayName(Messages.getMessage(p, "inventory.detection.no_active", "%name%", cible.getName())).build());
	}

	@Override
	public void manageInventory(InventoryClickEvent e, Material m, Player p, ActivedCheatHolder nh) {
		if (m.equals(Materials.ARROW))
			InventoryManager.open(NegativityInventory.GLOBAL_PLAYER, p, nh.getCible());
	}
}
