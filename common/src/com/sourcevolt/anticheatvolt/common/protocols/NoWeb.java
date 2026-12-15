package com.sourcevolt.anticheatvolt.common.protocols;

import static com.sourcevolt.anticheatvolt.api.item.Materials.WEB;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.block.Block;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerMoveEvent;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.potion.PotionEffectType;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.api.protocols.CheckConditions;
import com.sourcevolt.anticheatvolt.common.protocols.data.EmptyData;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class NoWeb extends Cheat {

	public NoWeb() {
		super(CheatKeys.NO_WEB, CheatCategory.MOVEMENT, WEB, EmptyData::new);
	}

	@Check(name = "speed", description = "Speed on web", conditions = { CheckConditions.SURVIVAL, CheckConditions.NO_FLY })
	public void onPlayerMove(PlayerMoveEvent e, VoltPlayer np) {
		Player p = e.getPlayer();
		if(p.hasPotionEffect(PotionEffectType.SPEED) || p.getFallDistance() > 1)
			return;
		Location from = e.getFrom();
		Location to = e.getFrom();
		double distance = to.distance(from);
		Block under = p.getWorld().getBlockAt((from.getX() + to.getX()) / 2, ((from.getY() + to.getY()) / 2) - 1, (from.getZ() + to.getZ()) / 2);
		if (under.getType() == WEB && distance > (p.getWalkSpeed() * 0.17)) { //&& distance > 0.13716039608514914) {
			boolean mayCancel = SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this, UniversalUtils.parseInPorcent(distance * 500), "speed", "Distance: " + distance + ", fallDistance: " + p.getFallDistance() + ", walkSpeed: " + p.getWalkSpeed());
			if(mayCancel && isSetBack())
				e.setCancelled(true);
		}
	}
}
