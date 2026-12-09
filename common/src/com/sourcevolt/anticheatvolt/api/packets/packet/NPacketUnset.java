package com.sourcevolt.anticheatvolt.api.packets.packet;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.universal.Version;

public interface NPacketUnset extends NPacket {

	@Override
	default void read(PacketSerializer serializer, Version version) {
		
	}
	
	void setPacketName(String name);

	@Override
	String getPacketName();

	void setPacketTypeCible(PacketType type);
	
	PacketType getPacketTypeCible();
}
