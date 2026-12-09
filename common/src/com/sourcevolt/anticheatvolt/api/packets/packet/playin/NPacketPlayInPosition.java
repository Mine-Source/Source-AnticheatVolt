package com.sourcevolt.anticheatvolt.api.packets.packet.playin;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayInPosition extends NPacketPlayInFlying {
	
	public NPacketPlayInPosition() {
		
	}

	@Override
	public void read(PacketSerializer serializer, Version version) {
		this.hasPos = true;
		this.hasLook = false;
		this.x = serializer.readDouble();
		this.y = serializer.readDouble();
		this.z = serializer.readDouble();
		super.read(serializer, version); // read ground value
	}
	
	@Override
	public PacketType getPacketType() {
		return PacketType.Client.POSITION;
	}
}
