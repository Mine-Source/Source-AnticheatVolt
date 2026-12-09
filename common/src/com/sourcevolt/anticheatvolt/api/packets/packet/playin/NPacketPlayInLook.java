package com.sourcevolt.anticheatvolt.api.packets.packet.playin;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayInLook extends NPacketPlayInFlying {
	
	public NPacketPlayInLook() {
		
	}
	
	@Override
	public void read(PacketSerializer serializer, Version version) {
		this.hasLook = true;
		this.hasPos = false;
		this.yaw = serializer.readFloat();
		this.pitch = serializer.readFloat();
		super.read(serializer, version); // read ground value
	}
	
	@Override
	public PacketType getPacketType() {
		return PacketType.Client.LOOK;
	}
}
