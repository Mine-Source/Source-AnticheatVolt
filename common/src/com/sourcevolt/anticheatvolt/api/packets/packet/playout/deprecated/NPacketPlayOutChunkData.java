package com.sourcevolt.anticheatvolt.api.packets.packet.playout.deprecated;

import com.sourcevolt.anticheatvolt.api.block.data.ChunkData;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.PacketType.Server;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayOut;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Version;

/**
 * Decodes the server chunk-data payload into the bounded per-viewer snapshot
 * representation used by compensated world history.
 */
public class NPacketPlayOutChunkData implements NPacketPlayOut {

	public ChunkData chunk;
	
	@Override
	public void read(PacketSerializer serializer, Version version) {
		boolean captureMaterialMap = Adapter.getAdapter().getConfig()
				.getBoolean("performance.capture-legacy-chunk-material-map", false);
		this.chunk = new ChunkData(serializer, version, captureMaterialMap);
		this.chunk.read();
	}
	
	@Override
	public PacketType getPacketType() {
		return Server.MAP_CHUNK;
	}
}
