package com.sourcevolt.anticheatvolt.api.packets.packet.playin;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayIn;
import com.sourcevolt.anticheatvolt.universal.Version;

/**
 * This packet appear in 1.9
 * 
 * @author Elikill58
 *
 */
public class NPacketPlayInTeleportAccept implements NPacketPlayIn {

	public int teleportId = 0;
	
	public NPacketPlayInTeleportAccept() {
		
	}

	@Override
	public void read(PacketSerializer serializer, Version version) {
		this.teleportId = serializer.readVarInt();
	}
	
	@Override
	public PacketType getPacketType() {
		return PacketType.Client.TELEPORT_ACCEPT;
	}
}
