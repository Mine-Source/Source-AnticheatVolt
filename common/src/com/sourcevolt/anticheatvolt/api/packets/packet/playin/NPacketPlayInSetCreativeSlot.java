package com.sourcevolt.anticheatvolt.api.packets.packet.playin;

import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.api.item.ItemStack;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayIn;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayInSetCreativeSlot implements NPacketPlayIn {

	public int slot;
	@Nullable
	public ItemStack item;
	
	public NPacketPlayInSetCreativeSlot() {

	}

	@Override
	public void read(PacketSerializer serializer, Version version) {
		this.slot = serializer.readShort();
		this.item = serializer.readItemStack(version);
	}

	@Override
	public PacketType getPacketType() {
		return PacketType.Client.SET_CREATIVE_SLOT;
	}
}
