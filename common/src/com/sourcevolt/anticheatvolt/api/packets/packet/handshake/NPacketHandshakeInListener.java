package com.sourcevolt.anticheatvolt.api.packets.packet.handshake;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.PacketType.Handshake;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketHandshake;

public class NPacketHandshakeInListener implements NPacketHandshake {

	@Override
	public PacketType getPacketType() {
		return Handshake.IN_LISTENER;
	}

}
