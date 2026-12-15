package com.sourcevolt.anticheatvolt.common.protocols;

import static com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils.parseInPorcent;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.EventPriority;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketReceiveEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerToggleActionEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerToggleActionEvent.ToggleAction;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInEntityAction;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInEntityAction.EnumPlayerAction;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInUseEntity;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInUseEntity.EnumEntityUseAction;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.common.protocols.data.SuperKnockbackData;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;

public class SuperKnockback extends Cheat implements Listeners {

	public SuperKnockback() {
		super(CheatKeys.SUPER_KNOCKBACK, CheatCategory.COMBAT, Materials.EYE_OF_ENDER, SuperKnockbackData::new);
	}

	@Check(name = "diff", description = "Check the time and when player sprint", conditions = {})
	public void onPacketReceive(PacketReceiveEvent e, VoltPlayer np, SuperKnockbackData data) {
		if (!e.hasPlayer())
			return;
		Player p = e.getPlayer();
		NPacket packet = e.getPacket();
		PacketType type = packet.getPacketType();
		long time = System.currentTimeMillis();
		if (!type.equals(PacketType.Client.ENTITY_ACTION) && !type.equals(PacketType.Client.USE_ENTITY)) {
			if (type.equals(PacketType.Client.POSITION)) {
				data.waiting = PacketWaiting.NOTHING;
				data.actionSneak = time;
			}
			return;
		}
		if (type.equals(PacketType.Client.ENTITY_ACTION)) {
			if (!(packet instanceof NPacketPlayInEntityAction)) return;
			NPacketPlayInEntityAction entityAction = (NPacketPlayInEntityAction) packet;
			if (!p.isSameId(entityAction.entityId))
				return;

			if (entityAction.action == EnumPlayerAction.START_SPRINTING
					|| entityAction.action == EnumPlayerAction.STOP_SPRINTING) {
				if (entityAction.action == EnumPlayerAction.START_SPRINTING) {
					if (data.waiting == PacketWaiting.FIRST_STOP) {
						data.waiting = PacketWaiting.SECOND_START;
					} else {
						data.waiting = PacketWaiting.FIRST_START;
						data.timeFirstStart = time;
					}
				} else if (entityAction.action == EnumPlayerAction.STOP_SPRINTING) {
					if (data.waiting == PacketWaiting.FIRST_START) {
						data.waiting = PacketWaiting.FIRST_STOP;
						data.timeStop = time;
					} else if (data.waiting == PacketWaiting.USE_ENTITY) {
						data.waiting = PacketWaiting.SECOND_STOP;
					}
				}
				if (data.actionSneak < 1000) {
					data.diffAction = data.actionSneak;
				}
				data.actionSneak = time;
			}
		} else {
			if (!(packet instanceof NPacketPlayInUseEntity)) return;
			NPacketPlayInUseEntity useEntity = (NPacketPlayInUseEntity) packet;
			if (useEntity.action != EnumEntityUseAction.ATTACK) {
				data.waiting = PacketWaiting.USE_ENTITY;
				return;
			}
			if (data.waiting == PacketWaiting.SECOND_START) {
				long diff = time - data.actionSneak;
				if (diff < 25) {
					long totalTimeDiff = data.timeStop - data.timeFirstStart;
					if (totalTimeDiff > 10)
						return;
					int amount = (int) ((10 - diff) * (10 - data.diffAction) * (10 - totalTimeDiff));
					if(SourceAnticheatVolt.alertMod(ReportType.VIOLATION, p, this, parseInPorcent(100 - (diff * totalTimeDiff)),
							"diff", "diff: " + diff + ", totalTime: " + totalTimeDiff + ", action: " + data.diffAction,
							null, amount) && isSetBack())
						e.setCancelled(true);
				}
			}
			data.waiting = PacketWaiting.USE_ENTITY;
		}
	}

	@EventListener(priority = EventPriority.POST)
	public void onToggle(PlayerToggleActionEvent e) {
		if (e.getAction().equals(ToggleAction.SPRINT) && e.isCancelled())
			VoltPlayer.getVoltPlayer(e.getPlayer()).<SuperKnockbackData>getCheckData(this).actionSneak = 0;
	}

	public static enum PacketWaiting {
		NOTHING, FIRST_START, FIRST_STOP, SECOND_START, SECOND_STOP, USE_ENTITY;
	}
}
