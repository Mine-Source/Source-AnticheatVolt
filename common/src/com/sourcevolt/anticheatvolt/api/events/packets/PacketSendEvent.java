package com.sourcevolt.anticheatvolt.api.events.packets;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;

public class PacketSendEvent extends PacketEvent {
	
	public PacketSendEvent(NPacket packet, Player p) {
		super(packet, p);
	}
}
