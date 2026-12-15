package com.sourcevolt.anticheatvolt.common.protocols;

import static com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys.AUTO_STEAL;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.inventory.InventoryAction;
import com.sourcevolt.anticheatvolt.api.events.inventory.InventoryClickEvent;
import com.sourcevolt.anticheatvolt.api.item.ItemStack;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.api.protocols.CheckConditions;
import com.sourcevolt.anticheatvolt.common.protocols.data.AutoStealData;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.bypass.checkers.ItemUseBypass;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class AutoSteal extends Cheat {

	public AutoSteal() {
		super(AUTO_STEAL, CheatCategory.PLAYER, Materials.CHEST, AutoStealData::new);
	}

	@Check(name = "time-click", description = "Time between 2 clicks", conditions = { CheckConditions.SURVIVAL,
			CheckConditions.NO_ON_BEDROCK })
	public void onInvClick(InventoryClickEvent e, VoltPlayer np, AutoStealData data) {
		Player p = e.getPlayer();
		ItemStack inHand = p.getItemInHand();
		if (inHand != null)
			if (ItemUseBypass.hasBypassWithClick(p, this, inHand, e.getAction().name()))
				return;
		long actual = System.currentTimeMillis(), dif = actual - data.invClick;
		int ping = p.getPing();
		if (e.getCurrentItem() != null) {
			if (data.invSlot == e.getSlot())
				data.invItem = e.getCurrentItem().getType();
			
			if (data.invItem == e.getCurrentItem().getType())
				return;
		}
		if (dif < 0 || data.invSlot == e.getSlot()) {
			data.invSlot = e.getSlot();
			data.invClick = actual;
			return;
		}
		int timeClick = getConfig().getInt("checks.time-click.time", 55);
		if ((ping + timeClick) >= dif && data.invSlot != e.getSlot()) {
			if (data.invWas && !e.getAction().equals(InventoryAction.LEFT_SHIFT)) {
				boolean mayCancel = SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this,
						UniversalUtils.parseInPorcent((100 + timeClick) - dif - ping), "time-click",
						"Time between 2 click: " + dif + ", action: " + e.getAction().name(),
						hoverMsg("main", "%time%", dif));
				if (isSetBack() && mayCancel)
					e.setCancelled(true);
			}
			data.invWas = true;
		} else
			data.invWas = false;
		data.invSlot = e.getSlot();
		data.invClick = actual;
	}
}
