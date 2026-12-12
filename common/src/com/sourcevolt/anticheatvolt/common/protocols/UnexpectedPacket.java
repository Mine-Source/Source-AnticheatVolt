package com.sourcevolt.anticheatvolt.common.protocols;

import com.sourcevolt.anticheatvolt.api.GameMode;
import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.entity.EntityDismountEvent;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketReceiveEvent;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.packets.PacketType.Client;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInEntityAction;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInEntityAction.EnumPlayerAction;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInHeldItemSlot;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.common.protocols.data.UnexpectedPacketData;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class UnexpectedPacket extends Cheat implements Listeners {

	public UnexpectedPacket() {
		super(CheatKeys.UNEXPECTED_PACKET, CheatCategory.PLAYER, Materials.JUKEBOX, UnexpectedPacketData::new);
	}

	@Check(name = "vehicle-steer", description = "When moving in vehicle, but not in vehicle")
	public void onPacketReceive(PacketReceiveEvent e, VoltPlayer np, UnexpectedPacketData data) {
		Player p = e.getPlayer();
		if (e.getPacket().getPacketType().equals(Client.STEER_VEHICLE)) {
			if (!p.isInsideVehicle() && p.getVehicle() != null && !data.waitGround) {
				long timeLeftVehicle = np.getTicks() - data.vehicleLeft;
				if (timeLeftVehicle < 20)
					return; // just left, strange packet but prevent issue
				long amount = timeLeftVehicle / 40;
				SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this, UniversalUtils.parseInPorcent(amount < 100 ? 50 + amount : 100), "vehicle-steer",
						"Actual vehicle: " + p.getVehicle() + ", timeLeft: " + timeLeftVehicle, new CheatHover.Literal("Say he's moving with vehicle when not in vehicle"),
						amount <= 0 ? 1 : (amount > 10000 ? 10000 : amount));
			}
		} else if (e.getPacket().getPacketType().equals(Client.ENTITY_ACTION)
				&& e.getPacket() instanceof NPacketPlayInEntityAction) {
			NPacketPlayInEntityAction action = (NPacketPlayInEntityAction) e.getPacket();
			if (action.action.equals(EnumPlayerAction.START_SNEAKING) && p.isInsideVehicle()) {
				data.waitGround = true;
			}
		}/* else if(e.getPacket().getPacketType().equals(Client.POSITION_LOOK)) {
			data.waitGround = false;
			data.vehicleLeft = 0;
		}*/
	}
	
	@EventListener
	public void onEntityDismount(EntityDismountEvent e) {
		if(e.getEntity() instanceof Player) {
			VoltPlayer np = VoltPlayer.getVoltPlayer((Player) e.getEntity());
			UnexpectedPacketData data = np.getCheckData(this);
			data.vehicleLeft = np.getTicks();
			data.waitGround = false;
		}
	}

	@Check(name = "spectator", description = "Spectate someone without in spectator")
	public void onSpectate(PacketReceiveEvent e) {
		Player p = e.getPlayer();
		if (e.getPacket().getPacketType().equals(Client.SPECTATE) && p.getGameMode().equals(GameMode.CREATIVE)) {
			SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this, 100, "spectator", "Spectate when using gamemode: " + p.getGameMode().name(),
					new CheatHover.Literal("Spectate someone when using " + p.getGameMode().getName()));
		}
	}

	@Check(name = "held-change", description = "Change held slot to the same")
	public void onHeldChange(PacketReceiveEvent e, UnexpectedPacketData data) {
		Player p = e.getPlayer();
		if (e.getPacket().getPacketType().equals(Client.HELD_ITEM_SLOT)
				&& e.getPacket() instanceof NPacketPlayInHeldItemSlot) {
			NPacketPlayInHeldItemSlot packet = (NPacketPlayInHeldItemSlot) e.getPacket();
			if (data.lastSlot == packet.slot) {
				if(data.timeSlot > 5)
					SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this, 100, "held-change", "Change held slot to the same: " + packet.slot, new CheatHover.Literal("Change held slot to the same"),
							packet.slot + data.timeSlot);
				data.timeSlot += 20;
			} else
				data.timeSlot = 0;
			data.lastSlot = packet.slot;
		} else if(data.timeSlot > 0 && e.getPacket().getPacketType().isFlyingPacket()) {
			data.timeSlot--;
		}
	}
}
