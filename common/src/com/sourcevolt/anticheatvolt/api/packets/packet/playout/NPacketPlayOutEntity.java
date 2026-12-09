package com.sourcevolt.anticheatvolt.api.packets.packet.playout;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.PacketType.Server;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayOut;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayOutEntity implements NPacketPlayOut {

	public int entityId;
	public double deltaX, deltaY, deltaZ;
	public float yaw, pitch;
	public boolean isGround;
	
	@Override
	public void read(PacketSerializer serializer, Version version) {
		this.entityId = serializer.readVarInt();
	}

	@Override
	public PacketType getPacketType() {
		return Server.ENTITY;
	}
}
