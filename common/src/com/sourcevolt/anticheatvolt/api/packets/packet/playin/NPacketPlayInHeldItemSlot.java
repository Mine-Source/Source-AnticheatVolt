package com.sourcevolt.anticheatvolt.api.packets.packet.playin;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayIn;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayInHeldItemSlot implements NPacketPlayIn {

	public int slot;

	public NPacketPlayInHeldItemSlot() {
		
	}

	@Override
	public void read(PacketSerializer serializer, Version version) {
		this.slot = serializer.readShort();
	}

	@Override
	public PacketType getPacketType() {
		return PacketType.Client.HELD_ITEM_SLOT;
	}
}
