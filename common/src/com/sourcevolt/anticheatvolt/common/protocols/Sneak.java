package com.sourcevolt.anticheatvolt.common.protocols;

import static com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys.SNEAK;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.sourceanticheatvolt.PlayerPacketsClearEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerMoveEvent;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.api.protocols.CheckConditions;
import com.sourcevolt.anticheatvolt.common.protocols.data.SneakData;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class Sneak extends Cheat {

	public Sneak() {
		super(SNEAK, CheatCategory.MOVEMENT, Materials.BLAZE_POWDER, SneakData::new);
	}

	@Check(name = "sneak-sprint", description = "Sneak while sprinting", conditions = { CheckConditions.SURVIVAL, CheckConditions.NO_FLY })
	public void onMove(PlayerMoveEvent e, VoltPlayer np, SneakData data) {
		Player p = e.getPlayer();
		if (data.wasSneaking && p.isSprinting()) {
			double distance = e.getFrom().distanceXZ(e.getTo()) / 2;
			if(p.getWalkSpeed() <= distance && p.getVelocity().length() < 0.5 && p.getFallDistance() < 1) { // high distance and no velocity
				data.buffer += 0.1;
				if(data.buffer > 0.5) {
					boolean mayCancel = SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this, UniversalUtils.parseInPorcent(80 + data.buffer * 10),
							"sneak-sprint", "Ws: " + p.getWalkSpeed() + ", speed: " + distance + ", fd: " + p.getFallDistance() + ", vel: " + p.getVelocity(), null, (long) data.buffer * 2);
					if(mayCancel && isSetBack()) {
						e.setCancelled(true);
						p.setSprinting(false);
					}
				}
			}
		} else
			data.buffer = 0;
		data.wasSneaking = p.isSneaking() && (p.isOnGround() || data.wasSneaking); // not sneak while on air, or be one time on ground
	}
	
	@Check(name = "packet", description = "Amount of sneacking packet")
	public void onPacketClear(PlayerPacketsClearEvent e, VoltPlayer np, SneakData data) {
		Player p = e.getPlayer();
		int entityAction = e.getPackets().getOrDefault(PacketType.Client.ENTITY_ACTION, 0);
		if(entityAction > 35){
			if(data.lastSecond){
				SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this, UniversalUtils.parseInPorcent(55 + entityAction), "packet",
						"EntityAction packet: " + entityAction);
				if(isSetBack())
					p.setSneaking(false);
			}
			data.lastSecond = true;
		} else
			data.lastSecond = false;
	}
}
