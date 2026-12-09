package com.sourcevolt.anticheatvolt.common.inventories.hook.players;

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
import com.sourcevolt.anticheatvolt.api.utils.InventoryUtils;
import com.sourcevolt.anticheatvolt.common.inventories.holders.players.ForgeModsHolder;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class ForgeModsInventory extends AbstractInventory<ForgeModsHolder> {

	public ForgeModsInventory() {
		super(NegativityInventory.FORGE_MODS, ForgeModsHolder.class);
	}
	
	public int slot = 0;
	
	@Override
	public void openInventory(Player mod, Object... args) {
		Player cible = (Player) args[0];
		slot = 0;
		NegativityPlayer np = NegativityPlayer.getNegativityPlayer(cible);
		Inventory inv = Inventory.createInventory(Inventory.NAME_FORGE_MOD_MENU, UniversalUtils.getMultipleOf(np.mods.size() + 1, 9, 1, 54), new ForgeModsHolder(cible));
		InventoryUtils.fillInventory(inv, Inventory.EMPTY);
		if(np.mods.size() == 0) {
			inv.set(4, ItemBuilder.Builder(Materials.DIAMOND).displayName("No mods").build());
		} else {
			np.mods.forEach((name, version) -> {
				inv.set(slot++, ItemBuilder.Builder(Materials.GRASS).displayName(name).lore(ChatColor.GRAY + "Version: " + version).build());
			});
		}
		inv.set(inv.getSize() - 1, ItemBuilder.Builder(Materials.ARROW).displayName(Messages.getMessage(mod, "inventory.back")).build());
		mod.openInventory(inv);
	}

	@Override
	public void manageInventory(InventoryClickEvent e, Material m, Player p, ForgeModsHolder nh) {
		if(m.equals(Materials.ARROW))
			InventoryManager.open(NegativityInventory.GLOBAL_PLAYER, p, nh.getCible());
	}
}
