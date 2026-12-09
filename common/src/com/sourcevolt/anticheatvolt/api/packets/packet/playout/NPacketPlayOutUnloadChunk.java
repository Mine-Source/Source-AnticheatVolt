package com.sourcevolt.anticheatvolt.api.packets.packet.playout;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.PacketType.Server;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayOut;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayOutUnloadChunk implements NPacketPlayOut {

	public int x, y;
	
	@Override
	public void read(PacketSerializer serializer, Version version) {
		this.x = serializer.readInt();
		this.y = serializer.readInt();
	}
	
	@Override
	public PacketType getPacketType() {
		return Server.UNLOAD_CHUNK;
	}
}
