package com.sourcevolt.anticheatvolt.api.packets.packet.playout;

import com.sourcevolt.anticheatvolt.api.block.BlockPosition;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.NamedVersion;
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
		read(serializer, version, version.getNamedVersion());
	}

	/** Decode with an explicit protocol table; also supports isolated parser tests. */
	public void read(PacketSerializer serializer, Version version, NamedVersion namedVersion) {
		this.pos = serializer.readBlockPosition(version);
		if (version.isNewerOrEquals(Version.V1_13)) {
			readModernBlockState(serializer, namedVersion);
		}
	}

	/** Reads the flattened protocol's global block-state VarInt. */
	public void readModernBlockState(PacketSerializer serializer, NamedVersion namedVersion) {
		resolveModernBlockState(serializer.readVarInt(), namedVersion);
	}

	/** Resolves an already-decoded flattened block-state ID. */
	public void resolveModernBlockState(int stateId, NamedVersion namedVersion) {
		this.stateId = stateId;
		this.type = namedVersion == null || !namedVersion.hasMaterialStateId(stateId)
				? null : namedVersion.getMaterial(stateId);
	}
	
	@Override
	public PacketType getPacketType() {
		return PacketType.Server.BLOCK_CHANGE;
	}

}
