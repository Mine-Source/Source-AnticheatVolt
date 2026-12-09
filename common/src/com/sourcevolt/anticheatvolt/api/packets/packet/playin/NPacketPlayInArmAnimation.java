package com.sourcevolt.anticheatvolt.api.packets.packet.playin;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayIn;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayInArmAnimation implements NPacketPlayIn {

	public long timestamp;
	
	public NPacketPlayInArmAnimation() {
		
	}

	@Override
	public void read(PacketSerializer serializer, Version version) {
		 // not read from packet ?
	}
	
	@Override
	public PacketType getPacketType() {
		return PacketType.Client.ARM_ANIMATION;
	}
}
