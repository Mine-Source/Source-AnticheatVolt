package com.sourcevolt.anticheatvolt.api.packets.packet.playin;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.PacketType.Client;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayIn;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayInCustomPayload implements NPacketPlayIn {

	public String channel;
	public byte[] data;
	
	@Override
	public void read(PacketSerializer serializer, Version version) {
		this.channel = serializer.readString();
		this.data = serializer.readAvailableBytes();
	}

	@Override
	public void write(PacketSerializer serializer, Version version) {
		serializer.writeString(channel);
		serializer.writeBytes(data);
	}

	@Override
	public PacketType getPacketType() {
		return Client.CUSTOM_PAYLOAD;
	}
}
