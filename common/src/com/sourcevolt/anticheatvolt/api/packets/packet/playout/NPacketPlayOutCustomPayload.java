package com.sourcevolt.anticheatvolt.api.packets.packet.playout;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.PacketType.Server;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayOut;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayOutCustomPayload implements NPacketPlayOut {

	public String channel;
	public byte[] data;

	public NPacketPlayOutCustomPayload() {}
	
	public NPacketPlayOutCustomPayload(String channel, byte[] data) {
		this.channel = channel;
		this.data = data;
	}
	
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
		return Server.CUSTOM_PAYLOAD;
	}
}
