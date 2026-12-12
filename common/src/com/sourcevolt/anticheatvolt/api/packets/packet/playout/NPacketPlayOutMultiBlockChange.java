package com.sourcevolt.anticheatvolt.api.packets.packet.playout;

import java.util.HashMap;

import com.sourcevolt.anticheatvolt.api.block.BlockPosition;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayOut;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayOutMultiBlockChange implements NPacketPlayOut {

	public long chunkX, chunkY, chunkZ;
	/**
	 * This field seems to appear since 1.16
	 */
	public boolean suppressLightUpdate;
	public HashMap<BlockPosition, Material> blockStates = new HashMap<>();
	/** Exact global protocol state IDs for modern per-viewer replication. */
	public HashMap<BlockPosition, Integer> blockStateIds = new HashMap<>();

	public NPacketPlayOutMultiBlockChange() {

	}

	@Override
	public void read(PacketSerializer serializer, Version version) {
		if (version.isNewerOrEquals(Version.V1_16)) {
			BlockPosition pos = serializer.readChunkSectionPosition();
			this.chunkX = pos.getX();
			this.chunkY = pos.getY();
			this.chunkZ = pos.getZ();
			if(!version.isNewerOrEquals(Version.V1_20))
				this.suppressLightUpdate = serializer.readBoolean();
			int amount = serializer.readVarInt();
			for (int i = 0; i < amount; i++) {
				long val = version.isNewerOrEquals(Version.V1_21_11)
						? Integer.toUnsignedLong(serializer.readVarInt()) : serializer.readVarLong();
				long blockStateId = val >> 12;
				int x = (int) ((chunkX << 4) + (val >>> 8 & 0xF));
				int y = (int) ((chunkY << 4) + (val >>> 0 & 0xF));
				int z = (int) ((chunkZ << 4) + (val >>> 4 & 0xF));
				BlockPosition blockPosition = new BlockPosition(x, y, z);
				blockStateIds.put(blockPosition, (int) blockStateId);
				blockStates.put(blockPosition, resolveMaterial(version, (int) blockStateId));
			}
		} else {
			this.chunkX = serializer.readInt();
			this.chunkZ = serializer.readInt();
			int amount = serializer.readVarInt();
			for (int i = 0; i < amount; i++) {
				BlockPosition blockPosition = serializer.readBlockPositionShort();
				int stateId = serializer.readVarInt();
				blockStateIds.put(blockPosition, stateId);
				blockStates.put(blockPosition, resolveMaterial(version, stateId));
			}
		}
	}

	private static Material resolveMaterial(Version version, int stateId) {
		com.sourcevolt.anticheatvolt.api.packets.nms.NamedVersion registry = version.getNamedVersion();
		if (version.isNewerOrEquals(Version.V1_13) && !registry.hasMaterialStateId(stateId)) {
			return null;
		}
		return registry.getMaterial(stateId);
	}

	@Override
	public PacketType getPacketType() {
		return PacketType.Server.MULTI_BLOCK_CHANGE;
	}

}
