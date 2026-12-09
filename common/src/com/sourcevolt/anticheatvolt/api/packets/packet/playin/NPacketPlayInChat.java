package com.sourcevolt.anticheatvolt.api.packets.packet.playin;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayIn;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayInChat implements NPacketPlayIn {

	public String message;
	//public Instant time; // seems to be since 1.18
	
	public NPacketPlayInChat() {
		
	}

	@Override
	public void read(PacketSerializer serializer, Version v) {
		this.message = serializer.readString();
	}

	@Override
	public PacketType getPacketType() {
		return PacketType.Client.CHAT;
	}
}
