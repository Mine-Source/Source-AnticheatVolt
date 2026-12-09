package com.sourcevolt.anticheatvolt.api.packets.packet.playout;

import com.sourcevolt.anticheatvolt.api.block.BlockPosition;
import com.sourcevolt.anticheatvolt.api.packets.LocatedPacket;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayOut;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayOutBlockBreakAnimation implements NPacketPlayOut, LocatedPacket {

	public int entityId;
	public BlockPosition pos;
	public int destroyStage;
	
	public NPacketPlayOutBlockBreakAnimation() {
		
	}
	
	@Override
	public void read(PacketSerializer serializer, Version version) {
	    this.entityId = serializer.readVarInt();
	    this.pos = serializer.readBlockPosition(version);
	    this.destroyStage = serializer.readUnsignedByte();
	}

	@Override
	public double getX() {
		return pos.getX();
	}

	@Override
	public double getY() {
		return pos.getY();
	}

	@Override
	public double getZ() {
		return pos.getZ();
	}

	@Override
	public PacketType getPacketType() {
		return PacketType.Server.BLOCK_BREAK_ANIMATION;
	}
}
