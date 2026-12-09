package com.sourcevolt.anticheatvolt.common.inventories.hook.players;

import java.util.ArrayList;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.colors.ChatColor;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.inventory.InventoryClickEvent;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory;
import com.sourcevolt.anticheatvolt.api.inventory.Inventory;
import com.sourcevolt.anticheatvolt.api.inventory.InventoryManager;
import com.sourcevolt.anticheatvolt.api.item.ItemBuilder;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.yaml.Configuration;
import com.sourcevolt.anticheatvolt.common.inventories.holders.players.AlertHolder;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.account.NegativityAccount;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.storage.account.NegativityAccountStorage;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class AlertInventory extends AbstractInventory<AlertHolder> {

	public AlertInventory() {
		super(NegativityInventory.ALERT, AlertHolder.class);
	}

	@Override
	public void openInventory(Player p, Object... args) {
		Player cible = (Player) args[0];
		NegativityPlayer np = NegativityPlayer.getNegativityPlayer(cible);
		List<Cheat> TO_SEE = new ArrayList<>();
		for (Cheat c : Cheat.values()) {
			Configuration config = Adapter.getAdapter().getConfig();
			boolean isActive = c.isActive();
			if ((config.getBoolean("inventory.alerts.only_cheat_active") && isActive)
					|| (!isActive && config.getBoolean("inventory.alerts.no_started_verif_cheat")))
				TO_SEE.add(c);
		}
		Inventory inv = Inventory.createInventory(Messages.getMessage(p, "inventory.alerts.inv_name"),
				UniversalUtils.getMultipleOf(TO_SEE.size() + 3, 9, 1, 54), new AlertHolder(cible));
		int slot = 0;
		for (Cheat c : TO_SEE) {
			if (c.getMaterial().getDefault() == null)
				Adapter.getAdapter().getLogger().error("Cannot find material for cheat " + c.getName());
			else {
				long warn = np.getWarn(c);
				inv.set(slot++,
						ItemBuilder.Builder(c.getMaterial())
								.displayName(Messages.getMessage(p, "inventory.alerts.item_name", "%exact_name%",
										c.getName(), "%warn%", np.getWarn(c)))
								.amount(warn == 0 ? 1 : (warn > Integer.MAX_VALUE ? 64 : (int) warn)).build());
			}
		}
		inv.set(inv.getSize() - 3, ItemBuilder.Builder(Materials.BONE).displayName(ChatColor.RESET + "" + ChatColor.GRAY + "Clear").build());
		inv.set(inv.getSize() - 2, ItemBuilder.Builder(Materials.ARROW).displayName(Messages.getMessage(p, "inventory.back")).build());
		inv.set(inv.getSize() - 1, Inventory.getCloseItem(p));
		p.openInventory(inv);
	}

	@Override
	public void actualizeInventory(Player p, Object... args) {
		Player cible = (Player) args[0];
		Inventory inv = p.getOpenInventory();
		NegativityPlayer np = NegativityPlayer.getNegativityPlayer(cible);
		List<Cheat> TO_SEE = new ArrayList<>();
		for (Cheat c : Cheat.values()) {
			Configuration config = Adapter.getAdapter().getConfig();
			boolean isActive = c.isActive();
			if ((config.getBoolean("inventory.alerts.only_cheat_active") && isActive)
					|| (!isActive && config.getBoolean("inventory.alerts.no_started_verif_cheat")))
				TO_SEE.add(c);
		}
		int slot = 0;
		for (Cheat c : TO_SEE)
			if (c.getMaterial().getDefault() == null)
				Adapter.getAdapter().getLogger().error("Cannot find material for cheat " + c.getName());
			else {
				long warn = np.getWarn(c);
				inv.set(slot++,
					ItemBuilder.Builder(c.getMaterial())
							.displayName(Messages.getMessage(p, "inventory.alerts.item_name", "%exact_name%",
									c.getName(), "%warn%", np.getWarn(c)))
							.amount(warn == 0 ? 1 : (warn > Integer.MAX_VALUE ? 64 : (int) warn)).build());
			}
		p.updateInventory();
	}

	@Override
	public void manageInventory(InventoryClickEvent e, Material m, Player p, AlertHolder nh) {
		Player cible = nh.getCible();
		if (m.equals(Materials.ARROW))
			InventoryManager.open(NegativityInventory.GLOBAL_PLAYER, p, cible);
		else if (m.equals(Materials.BONE)) {
			NegativityAccount account = NegativityAccount.get(cible.getUniqueId());
			for (Cheat c : Cheat.values()) {
				account.setWarnCount(c, 0);
			}
			actualizeInventory(p, cible);
			NegativityAccountStorage.getStorage().saveAccount(account);
		}
	}
}
