package com.sourcevolt.anticheatvolt.api.packets.packet.playout;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.PacketType.Server;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayOut;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayOutEntityDestroy implements NPacketPlayOut {

	public int[] entityIds;
	
	@Override
	public void read(PacketSerializer serializer, Version version) {
		if(version.equals(Version.V1_17)) {
			this.entityIds = new int[1];
			this.entityIds[0] = serializer.readVarInt();
		} else {
			this.entityIds = new int[serializer.readVarInt()];
			for(int i = 0; i < entityIds.length; i++)
				entityIds[i] = serializer.readVarInt();
		}
	}
	
	@Override
	public PacketType getPacketType() {
		return Server.ENTITY_DESTROY;
	}
}
