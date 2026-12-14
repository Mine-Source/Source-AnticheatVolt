package com.sourcevolt.anticheatvolt.common;

import java.util.concurrent.ThreadLocalRandom;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.block.Block;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.EventPriority;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketReceiveEvent;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketSendEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerMoveEvent;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.location.World;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInFlying;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInPong;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInPositionLook;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutEntityEffect;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutEntityVelocity;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutPing;
import com.sourcevolt.anticheatvolt.api.potion.PotionEffectType;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.utils.Maths;

public class PacketListener implements Listeners {

	static boolean hasValidInboundWrapper(PacketType type, Object packet) {
		if (type == null || packet == null) {
			return false;
		}
		if (type.isFlyingPacket()) {
			return packet instanceof NPacketPlayInFlying;
		}
		return type != PacketType.Client.PONG || packet instanceof NPacketPlayInPong;
	}

	static boolean hasValidOutboundWrapper(PacketType type, Object packet) {
		if (type == null || packet == null) {
			return false;
		}
		if (type == PacketType.Server.ENTITY_EFFECT) {
			return packet instanceof NPacketPlayOutEntityEffect;
		}
		if (type == PacketType.Server.ENTITY_VELOCITY) {
			return packet instanceof NPacketPlayOutEntityVelocity;
		}
		return true;
	}

	@EventListener
	public void onPacketReceive(PacketReceiveEvent e) {
		if(!e.hasPlayer() || e.getPacket().getPacketType() == null)
			return;
		Player p = e.getPlayer();
		NPacket packet = e.getPacket();
		VoltPlayer np = VoltPlayer.getVoltPlayer(p);
		PacketType type = packet.getPacketType();
		if (!hasValidInboundWrapper(type, packet)) {
			return;
		}
		if(type.isFlyingPacket()) {
			NPacketPlayInFlying flying = (NPacketPlayInFlying) packet;
			if(flying.hasLook || flying.hasPos) // if it's real flying
				np.packets.put(type, np.packets.getOrDefault(type, 0) + 1);
			if(flying.hasLook && np.shouldCheckSensitivity) {
				
				double deltaPitch = flying.pitch - np.doubles.get(CheatKeys.ALL, "sens-pitch", 0.0);
				double lastDeltaPitch = np.doubles.get(CheatKeys.ALL, "sens-delta-pitch", 0.0);

				float actualGcd = (float) Maths.getGcd(Math.abs(deltaPitch), Math.abs(lastDeltaPitch));
				double sensModifier = Math.cbrt(0.8333 * actualGcd);
				double tmpSens = ((1.666 * sensModifier) - 0.3333) * 200;
				np.doubles.set(CheatKeys.ALL, "sens-delta-pitch", deltaPitch);
				np.doubles.set(CheatKeys.ALL, "sens-pitch", (double) flying.pitch);	
				if(tmpSens > 0 && tmpSens < 200) {
					if((int) np.sensitivity == (int) tmpSens) {
						int nb = np.ints.get(CheatKeys.ALL, "sens-nb", 0);
						if(nb >= 4) {
							np.shouldCheckSensitivity = false;
							np.doubles.remove(CheatKeys.ALL, "sens-delta-pitch");
							np.doubles.remove(CheatKeys.ALL, "sens-pitch");
							np.doubles.remove(CheatKeys.ALL, "sens-nb");
						}
						np.ints.set(CheatKeys.ALL, "sens-nb", nb + 1);
					} else
						np.ints.set(CheatKeys.ALL, "sens-nb", 0);
					np.sensitivity = tmpSens;
				}
			}
			if(flying.hasPos) {
				World w = p.getWorld();
				if (np.isFreeze && !flying.getLocation(w).clone().sub(0, 1, 0).getBlock().getType().equals(Materials.AIR)) {
					// Paper's native PlayerMoveEvent bridge performs the real cancellation.
					return;
				}
				
				// np.delta is captured by VoltPacketInListener before it updates
				// the cached player location; reading p.getLocation() here would yield
				// the destination and collapse every packet delta to zero.
				Location actualLocation = p.getLocation();
				if (actualLocation == null) {
					actualLocation = flying.getLocation(w);
				}
				np.lastLocations.add(actualLocation.clone());
				if(np.lastLocations.size() >= 10)
					np.lastLocations.remove(0); // limit to 10 last loc

				Block blockUnder = w.getBlockAt(actualLocation.getX(), actualLocation.getY() - 1, actualLocation.getZ());
				Block blockUp = w.getBlockAt(actualLocation.getX(), actualLocation.getY() + 1, actualLocation.getZ());
				if(blockUnder.getType().getId().contains("ICE") || blockUp.getType().getId().contains("ICE")) {
					np.iceCounter = 5;
				} else if(flying.isGround && np.iceCounter > 0) {
					np.iceCounter--;
				}
				if(blockUp.getType().isSolid())
					np.blockAbove = 4;
				else if(np.blockAbove > 0)
					np.blockAbove--;
			}
			if(flying instanceof NPacketPlayInPositionLook)
				np.isTeleporting = false;
		} else
			np.packets.put(type, np.packets.getOrDefault(type, 0) + 1);
		if (type == PacketType.Client.KEEP_ALIVE || type == PacketType.Client.POSITION) {
			np.isAttacking(); // refresh compatibility field from the monotonic attack window
			p.applyTheoricVelocity();
		} else if (type == PacketType.Client.PONG) {
			NPacketPlayInPong pong = (NPacketPlayInPong) packet;
			if(np.idWaitingAppliedVelocity != -1 && np.idWaitingAppliedVelocity == pong.id) {
				p.applyTheoricVelocity();
				np.idWaitingAppliedVelocity = -1;
			}
		}
		// Processors are created with VoltPlayer and remain stable until logout.
		// Iterate directly to avoid one temporary list allocation per inbound packet.
		var processors = np.getCheckProcessors();
		for (int i = 0, size = processors.size(); i < size; i++) {
			processors.get(i).handlePacketReceived(e);
		}
	}

	@EventListener(priority = EventPriority.PRE)
	public void onJumpBoostUse(PlayerMoveEvent e) {
		Player p = e.getPlayer();
		VoltPlayer np = VoltPlayer.getVoltPlayer(p);
		double amplifier = (p.hasPotionEffect(PotionEffectType.JUMP)
				? p.getPotionEffect(PotionEffectType.JUMP).get().getAmplifier()
				: 0);
		if (p.isOnGround() && amplifier == 0)
			np.isUsingJumpBoost = false;
		
	}

	@EventListener(priority = EventPriority.PRE)
	public void onJumpBoostUse(PacketSendEvent e) {
		if(!e.hasPlayer())
			return;
		Player p = e.getPlayer();
		PacketType type = e.getPacket().getPacketType();
		if (!hasValidOutboundWrapper(type, e.getPacket())) {
			return;
		}
		VoltPlayer np = VoltPlayer.getVoltPlayer(p);
		// The processor collection is stable for the lifetime of this player.
		var processors = np.getCheckProcessors();
		for (int i = 0, size = processors.size(); i < size; i++) {
			processors.get(i).handlePacketSent(e);
		}
		if (e.getPacket().getPacketType().equals(PacketType.Server.ENTITY_EFFECT)) {
			NPacketPlayOutEntityEffect packet = (NPacketPlayOutEntityEffect) e.getPacket();
			if (packet.type == PotionEffectType.JUMP)
				np.isUsingJumpBoost = true;
		} else if(type.equals(PacketType.Server.ENTITY_TELEPORT)
				|| type.equals(PacketType.Server.ENTITY_POSITION_SYNC))
			np.isTeleporting = true;
		else if(type.equals(PacketType.Server.ENTITY_VELOCITY)) {
			NPacketPlayOutEntityVelocity packet = (NPacketPlayOutEntityVelocity) e.getPacket();
			if(!p.isSameId(packet.entityId)) // not giving velocity to itself - not useful to send packet
				return;
			int randomNb = ThreadLocalRandom.current().nextInt();
			if(randomNb == -1)
				randomNb = -26;
			p.queuePacket(new NPacketPlayOutPing(np.idWaitingAppliedVelocity = randomNb));
		}
	}
}
