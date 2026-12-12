package com.sourcevolt.anticheatvolt.api.inventory;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.inventory.InventoryClickEvent;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory.SourceAnticheatVoltInventory;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.common.inventories.hook.ReportInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.admin.AdminAlertInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.admin.AdminInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.admin.LangInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.admin.ban.BanManagerInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.admin.ban.BanProcessorManagerInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.admin.detections.CheatChecksInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.admin.detections.CheatDescriptionInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.admin.detections.CheatManagerInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.admin.detections.OneCheatInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.admin.detections.OneSpecialInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.admin.detections.SpecialManagerInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.admin.warn.WarnManagerInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.admin.warn.WarnProcessorManagerInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.mod.FreezeInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.mod.ModInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.players.ActivedCheatInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.players.AlertInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.players.BanInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.players.ForgeModsInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.players.GlobalPlayerInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.players.KickInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.players.SeeProofInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.players.SeeReportInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.players.SeeWarnInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.players.WarnInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.players.offline.AlertOfflineInventory;
import com.sourcevolt.anticheatvolt.common.inventories.hook.players.offline.GlobalPlayerOfflineInventory;
import com.sourcevolt.anticheatvolt.universal.Adapter;

public class InventoryManager implements Listeners {
	
	public InventoryManager() {
		new ActivedCheatInventory();
		new AdminInventory();
		new AdminAlertInventory();
		new AlertInventory();
		new AlertOfflineInventory();
		new BanInventory();
		new BanManagerInventory();
		new BanProcessorManagerInventory();
		new GlobalPlayerInventory();
		new GlobalPlayerOfflineInventory();
		new CheatManagerInventory();
		new CheatDescriptionInventory();
		new SpecialManagerInventory();
		new ForgeModsInventory();
		new FreezeInventory();
		new LangInventory();
		new ModInventory();
		new OneCheatInventory();
		new CheatChecksInventory();
		new OneSpecialInventory();
		new SeeReportInventory();
		new ReportInventory();
		new KickInventory();
		new WarnInventory();
		new WarnManagerInventory();
		new WarnProcessorManagerInventory();
		new SeeWarnInventory();
		new SeeProofInventory();
		AbstractInventory.getInventories().forEach(AbstractInventory::load);
	}
	
	@EventListener
	public void onInventoryClick(InventoryClickEvent e) {
		PlatformHolder holder = e.getClickedInventory().getHolder();
		if(!(holder instanceof VoltHolder)) 
			return;
		VoltHolder nh = ((VoltHolder) holder).getBasicHolder();
		for(AbstractInventory inv : AbstractInventory.getInventories()) {
			if(inv.isInstance(nh)) {
				e.setCancelled(true);
				Player p = e.getPlayer();
				Material m = e.getCurrentItem().getType();
				if (m.equals(Materials.BARRIER)) {
					p.closeInventory();
				} else {
					CompletableFuture.runAsync(() -> inv.manageInventory(e, m, p, nh)); // do all inventory things async
				}
				return;
			}
		}
	}
	
	public static Optional<AbstractInventory<?>> getInventory(SourceAnticheatVoltInventory type) {
		for(AbstractInventory<?> inv : AbstractInventory.getInventories())
			if(inv.getType().equals(type))
				return Optional.of(inv);
		return Optional.empty();
	}
	
	/**
	 * Open the sourceanticheatvolt inventory of the given type
	 * Does nothing if the inventory is not found
	 * 
	 * @param type the type of the ivnetnory which have to be showed
	 * @param p the player that have to see the inventory
	 * @param args the arguments to open the inventory
	 */
	public static void open(SourceAnticheatVoltInventory type, Player p, Object... args) {
		CompletableFuture.runAsync(() -> getInventory(type).ifPresent((inv) -> {
			try {
				inv.openInventory(p, args);
			} catch (Exception e) {
				Adapter.getAdapter().getLogger().printError("Failed to open inventory " + type + " for " + p.getName(), e);
			}
		}));
	}
}
