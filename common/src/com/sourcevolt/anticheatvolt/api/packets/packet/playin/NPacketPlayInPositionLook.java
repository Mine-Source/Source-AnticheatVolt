package com.sourcevolt.anticheatvolt.api.packets.packet.playin;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayInPositionLook extends NPacketPlayInFlying {

	public NPacketPlayInPositionLook() {
		
	}

	@Override
	public void read(PacketSerializer serializer, Version version) {
		this.hasPos = true;
		this.hasLook = true;
		this.x = serializer.readDouble();
		this.y = serializer.readDouble();
		this.z = serializer.readDouble();
		this.yaw = serializer.readFloat();
		this.pitch = serializer.readFloat();
		super.read(serializer, version); // read ground value
	}
	
	@Override
	public PacketType getPacketType() {
		return PacketType.Client.POSITION_LOOK;
	}
}
