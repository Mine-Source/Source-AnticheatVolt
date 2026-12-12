package com.sourcevolt.anticheatvolt.common.inventories.hook.players.offline;

import static com.sourcevolt.anticheatvolt.universal.Messages.getMessage;
import static com.sourcevolt.anticheatvolt.common.inventories.hook.players.GlobalPlayerInventory.getClickItem;

import java.util.ArrayList;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.colors.ChatColor;
import com.sourcevolt.anticheatvolt.api.entity.OfflinePlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.inventory.InventoryClickEvent;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory;
import com.sourcevolt.anticheatvolt.api.inventory.Inventory;
import com.sourcevolt.anticheatvolt.api.inventory.InventoryManager;
import com.sourcevolt.anticheatvolt.api.item.ItemBuilder;
import com.sourcevolt.anticheatvolt.api.item.ItemStack;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.utils.InventoryUtils;
import com.sourcevolt.anticheatvolt.common.inventories.holders.players.offline.CheckMenuOfflineHolder;
import com.sourcevolt.anticheatvolt.universal.Minerate;
import com.sourcevolt.anticheatvolt.universal.account.VoltAccount;
import com.sourcevolt.anticheatvolt.universal.ban.BanManager;
import com.sourcevolt.anticheatvolt.universal.permissions.Perm;
import com.sourcevolt.anticheatvolt.universal.warn.WarnManager;

public class GlobalPlayerOfflineInventory extends AbstractInventory<CheckMenuOfflineHolder> {
	
	public GlobalPlayerOfflineInventory() {
		super(SourceAnticheatVoltInventory.GLOBAL_PLAYER_OFFLINE, CheckMenuOfflineHolder.class);
	}

	@Override
	public void openInventory(Player p, Object... args) {
		OfflinePlayer cible = (OfflinePlayer) args[0];
		Inventory inv = Inventory.createInventory(Inventory.NAME_CHECK_MENU, 27, new CheckMenuOfflineHolder(cible));
		InventoryUtils.fillInventory(inv, Inventory.EMPTY);
		VoltAccount account = VoltAccount.get(cible.getUniqueId());
		Minerate minerate = account.getMinerate();
		/*int betterClick = account.getMostClicksPerSecond();
		
		inv.set(0, GlobalPlayerInventory.getClickItem(Messages.getMessage(p, "inventory.main.max_click", "%clicks%", String.valueOf(betterClick)), betterClick).build());
		
		inv.set(3, ItemBuilder.Builder(Materials.PAPER).displayName(Messages.getMessage(p, "inventory.main.see_alerts", "%name%", cible.getName())).build());
		inv.set(5, ItemBuilder.Builder(Materials.APPLE).displayName(Messages.getMessage(p, "inventory.main.active_report", "%name%", cible.getName())).build());
		
		inv.set(8, ItemBuilder.getSkullItem(cible, p));
		inv.set(9, ItemBuilder.Builder(Materials.DIAMOND_PICKAXE).displayName("Minerate").lore(minerate.getInventoryLoreString()).build());

		if(!BanManager.getSanctions().isEmpty() && Perm.hasPerm(p, Perm.BAN)) {
			inv.set(13, ItemBuilder.Builder(Materials.ANVIL).displayName("Ban").build());
		}
		if(!WarnManager.getSanctions().isEmpty() && Perm.hasPerm(p, Perm.WARN)) {
			inv.set(14, ItemBuilder.Builder(Materials.COMPASS).displayName("Warn").build());
		}

		inv.set(17, Inventory.getCloseItem(p));
		p.openInventory(inv);*/

		inv.set(0, ItemBuilder.getSkullItem(cible, p));

		List<ItemStack> sanctionItems = new ArrayList<>();
		if(!BanManager.getSanctions().isEmpty() && Perm.hasPerm(p, Perm.BAN) && BanManager.banActive)
			sanctionItems.add(ItemBuilder.Builder(Materials.ANVIL).displayName("Ban").build());
		if(!WarnManager.getSanctions().isEmpty() && Perm.hasPerm(p, Perm.WARN) && WarnManager.warnActive)
			sanctionItems.add(ItemBuilder.Builder(Materials.COMPASS).displayName("Warn").build());

		if(sanctionItems.size() == 1)
			inv.set(4, sanctionItems.get(0));
		else if(!sanctionItems.isEmpty()) { // can only be upper than 1
			inv.set(3, sanctionItems.remove(0)); // get first
			inv.set(5, sanctionItems.remove(0)); // get second
			if(!sanctionItems.isEmpty()) // if stay one
				inv.set(4, sanctionItems.remove(0));
		}

		inv.set(8, Inventory.getCloseItem(p));
		
		inv.set(9, ItemBuilder.Builder(Materials.DIAMOND_PICKAXE).displayName("Minerate").lore(minerate.getInventoryLoreString()).build());
		Object[] clickPlaceholders = new Object[] {"%last_clicks%", 0, "%max_clicks%", account.getMostClicksPerSecond()};
		inv.set(10, getClickItem(getMessage(p, "inventory.main.clicks.name", clickPlaceholders), account.getMostClicksPerSecond()).lore(getMessage(p, "inventory.main.clicks.lore", clickPlaceholders)).build());
		inv.set(11, ItemBuilder.Builder(Materials.BONE).displayName(ChatColor.GRAY + "Clear clicks").build());

		inv.set(16, ItemBuilder.Builder(Materials.BOOK).displayName(getMessage(p, "inventory.main.see_proofs", "%name%", cible.getName())).build());
		inv.set(17, ItemBuilder.Builder(Materials.PAPER).displayName(getMessage(p, "inventory.main.see_alerts", "%name%", cible.getName())).build());
		
		inv.set(25, ItemBuilder.Builder(Materials.APPLE).displayName(getMessage(p, "inventory.main.active_report", "%name%", cible.getName())).build());
		inv.set(26, ItemBuilder.Builder(Materials.BEACON).displayName(getMessage(p, "inventory.main.active_warn", "%name%", cible.getName())).build());
		p.openInventory(inv);
	}

	@Override
	public void manageInventory(InventoryClickEvent e, Material m, Player p, CheckMenuOfflineHolder nh) {
		OfflinePlayer cible = nh.getCible();
		if(m.equals(Materials.APPLE)) {
			InventoryManager.open(SourceAnticheatVoltInventory.SEE_REPORT, p, cible);
		} else if(m.equals(Materials.BEACON)) {
			InventoryManager.open(SourceAnticheatVoltInventory.WARN_SEE, p, cible);
		} else if(m.equals(Materials.BOOK)) {
			InventoryManager.open(SourceAnticheatVoltInventory.SEE_PROOF, p, cible);
		} else if(m.equals(Materials.PAPER)) {
			InventoryManager.open(SourceAnticheatVoltInventory.ALERT_OFFLINE, p, cible);
		} else if(m.equals(Materials.ANVIL)) {
			InventoryManager.open(SourceAnticheatVoltInventory.BAN, p, cible);
		}
	}
}
