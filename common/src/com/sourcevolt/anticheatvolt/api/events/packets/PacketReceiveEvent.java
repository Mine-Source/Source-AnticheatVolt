package com.sourcevolt.anticheatvolt.api.events.packets;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;

/**
 * For cancelling, use {@link PacketPreReceiveEvent}
 * 
 * @author Elikill58
 */
public class PacketReceiveEvent extends PacketEvent {
	
	public PacketReceiveEvent(NPacket packet, Player p) {
		super(packet, p);
	}
	
	public void setCancelled(boolean sanatize) {
		
	}
}
