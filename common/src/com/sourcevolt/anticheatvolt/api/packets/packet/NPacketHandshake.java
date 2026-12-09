package com.sourcevolt.anticheatvolt.api.packets.packet;

import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.universal.Version;

public interface NPacketHandshake extends NPacket {

	@Override
	default void read(PacketSerializer serializer, Version version) {
		// TODO Not supported yet
	}
}
