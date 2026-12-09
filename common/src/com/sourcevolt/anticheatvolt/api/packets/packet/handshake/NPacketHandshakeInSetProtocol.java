package com.sourcevolt.anticheatvolt.api.packets.packet.handshake;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.PacketType.Handshake;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketHandshake;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Version;
import com.sourcevolt.anticheatvolt.universal.logger.Debug;

public class NPacketHandshakeInSetProtocol implements NPacketHandshake {

	public int protocol, port, nextState;
	public String hostname;
	
	public NPacketHandshakeInSetProtocol() {
		
	}
	
	@Override
	public void read(PacketSerializer serializer, Version version) {
		try {
		    this.protocol = serializer.readVarInt();
		    this.hostname = serializer.readString(32767);
		    this.port = serializer.readUnsignedShort();
		    this.nextState = serializer.readVarInt();
		} catch (Exception e) {
			Adapter.getAdapter().debug(Debug.FEATURE, "Wrong handshake read: " + e.getMessage());
		}
	}
	
	@Override
	public PacketType getPacketType() {
		return Handshake.IS_SET_PROTOCOL;
	}

}
