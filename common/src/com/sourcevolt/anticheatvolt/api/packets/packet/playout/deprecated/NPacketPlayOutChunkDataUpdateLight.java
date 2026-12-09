package com.sourcevolt.anticheatvolt.api.packets.packet.playout.deprecated;

import com.sourcevolt.anticheatvolt.api.block.data.ChunkData;
import com.sourcevolt.anticheatvolt.api.block.data.LightData;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.PacketType.Server;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayOut;
import com.sourcevolt.anticheatvolt.universal.Version;

/**
 * This packet should not well read informations. You should not use it.
 */
@Deprecated
public class NPacketPlayOutChunkDataUpdateLight implements NPacketPlayOut {

	public ChunkData chunk;
	public LightData light;
	
	@Override
	public void read(PacketSerializer serializer, Version version) {
		this.chunk = new ChunkData(serializer, version);
		this.chunk.read();
		this.light = new LightData(serializer, version);
	}
	
	@Override
	public PacketType getPacketType() {
		return Server.LEVEL_CHUNK_LIGHT;
	}
}
