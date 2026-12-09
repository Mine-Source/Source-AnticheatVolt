package com.sourcevolt.anticheatvolt.api.packets.packet.playout;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.PacketType.Server;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayOut;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayOutEntityHeadRotation implements NPacketPlayOut {

	public int entityId;
	public float yaw;
	
	@Override
	public void read(PacketSerializer serializer, Version version) {
		this.entityId = serializer.readVarInt();
		this.yaw = (serializer.readByte() * 360f) / 256f;
	}

	@Override
	public PacketType getPacketType() {
		return Server.ENTITY_HEAD_ROTATION;
	}
}
