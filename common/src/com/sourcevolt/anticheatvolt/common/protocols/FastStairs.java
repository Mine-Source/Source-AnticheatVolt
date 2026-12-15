package com.sourcevolt.anticheatvolt.common.protocols;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerMoveEvent;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.potion.PotionEffectType;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.api.protocols.CheckConditions;
import com.sourcevolt.anticheatvolt.common.protocols.data.FastStairsData;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class FastStairs extends Cheat {

	public FastStairs() {
		super(CheatKeys.FAST_STAIRS, CheatCategory.MOVEMENT, Materials.BRICK_STAIRS, FastStairsData::new);
	}

	@Check(name = "distance", description = "Check distance", conditions = { CheckConditions.SURVIVAL })
	public void onMove(PlayerMoveEvent e, VoltPlayer np, FastStairsData data) {
		Player p = e.getPlayer();
		String blockName = e.getTo().clone().sub(0, 0.0001, 0).getBlock().getType().getId();
		if (!blockName.contains("STAIRS") || p.hasPotionEffect(PotionEffectType.SPEED)) {
			data.distance = 0;
			return;
		}
		Location from = e.getFrom().clone();
		from.setY(e.getTo().getY());
		double distance = from.distance(e.getTo()), lastDistance = data.distance;
		if (distance > 0.452 && lastDistance > distance && p.getFallDistance() == 0) {
			boolean mayCancel = SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this,
					UniversalUtils.parseInPorcent(distance * 140), "distance", "No fall damage. Block: " + blockName
							+ ", distance: " + distance + ", lastDistance: " + lastDistance,
					hoverMsg("main", "%distance%", String.format("%.2f", distance)));
			if (mayCancel && isSetBack())
				e.setCancelled(true);
		}
		data.distance = distance;
	}
}
