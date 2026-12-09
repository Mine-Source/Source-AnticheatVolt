package com.sourcevolt.anticheatvolt.common.protocols;

import static com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys.FAST_BOW;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.colors.ChatColor;
import com.sourcevolt.anticheatvolt.api.entity.EntityType;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.entity.EntityShootBowEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerInteractEvent;
import com.sourcevolt.anticheatvolt.api.item.ItemStack;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.common.protocols.data.FastBowData;
import com.sourcevolt.anticheatvolt.universal.FlyingReason;
import com.sourcevolt.anticheatvolt.universal.Negativity;
import com.sourcevolt.anticheatvolt.universal.bypass.checkers.ItemUseBypass;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;
import com.sourcevolt.anticheatvolt.universal.verif.VerifData;
import com.sourcevolt.anticheatvolt.universal.verif.VerifData.DataType;
import com.sourcevolt.anticheatvolt.universal.verif.data.LongDataCounter;

public class FastBow extends Cheat implements Listeners {

	public static final DataType<Long> TIME_SHOT = new DataType<Long>("time_shot", "Time between shot", () -> new LongDataCounter());
	
	public FastBow() {
		super(FAST_BOW, CheatCategory.COMBAT, Materials.BOW, FastBowData::new, CheatDescription.VERIF);
	}
	
	@Check(name = "last-shot", description = "Time with last shot")
	public void onPlayerInteract(PlayerInteractEvent e, NegativityPlayer np, FastBowData data) {
		Player p = e.getPlayer();
		ItemStack item = p.getItemInHand();
		if(item == null)
			return;
		
		if (item.getType().equals(Materials.BOW) && e.getAction().name().contains("RIGHT_CLICK") && p.getInventory().contains(Materials.ARROW)) {
			if(ItemUseBypass.hasBypassWithClick(p, this, item, e.getAction().name()))
				return;
			np.flyingReason = FlyingReason.BOW;
			long actual = System.currentTimeMillis(), dif = actual - data.lastShot;
			recordData(p.getUniqueId(), TIME_SHOT, dif);
			if (data.lastShot != 0) {
				int ping = p.getPing();
				if (dif < (200 + ping)) {
					boolean mayCancel = Negativity.alertMod(dif == 0 ? ReportType.VIOLATION : ReportType.WARNING, p, this,
							UniversalUtils.parseInPorcent((dif < (50 + ping) ? 200 : 100) - dif - ping), "last-shot",
							"Player use Bow, last shot: " + data.lastShot + " Actual time: " + actual + " Difference: " + dif,
							hoverMsg("main", "%time%", dif));
					if(isSetBack() && mayCancel)
						e.setCancelled(true);
				}
			}
			data.lastShot = actual;
		}
	}
	
	@EventListener
	public void onShot(EntityShootBowEvent e){
		if(e.getEntity().getType().equals(EntityType.PLAYER))
			NegativityPlayer.getNegativityPlayer((Player) e.getEntity()).flyingReason = FlyingReason.BOW;
	}
	
	@Override
	public String makeVerificationSummary(VerifData data, NegativityPlayer np) {
		return "Time between shot : " + ChatColor.YELLOW + data.getData(TIME_SHOT).getAverage();
	}
}
