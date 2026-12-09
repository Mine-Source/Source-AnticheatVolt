package com.sourcevolt.anticheatvolt.api.packets.packet.playout;

import com.sourcevolt.anticheatvolt.api.block.BlockPosition;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayOut;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayOutBlockChange implements NPacketPlayOut {

	public BlockPosition pos;
	public long stateId;
	public Material type;
	
	public NPacketPlayOutBlockChange(BlockPosition pos, long state) {
		this.pos = pos;
		this.stateId = state;
	}
	
	public NPacketPlayOutBlockChange() {
		
	}
	
	@Override
	public void read(PacketSerializer serializer, Version version) {
		this.pos = serializer.readBlockPosition(version);
		/*this.stateId = serializer.readVarInt();
		this.type = version.getNamedVersion().getMaterial((int) (stateId));*/
	}
	
	@Override
	public PacketType getPacketType() {
		return PacketType.Server.BLOCK_CHANGE;
	}

}
