package com.sourcevolt.anticheatvolt.api.events.packets;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.PlayerEvent;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;

public abstract class PacketEvent extends PlayerEvent {
	
	private final NPacket packet;
	
	public PacketEvent(NPacket packet, Player p) {
		super(p);
		this.packet = packet;
	}
	
	public NPacket getPacket() {
		return packet;
	}
}
