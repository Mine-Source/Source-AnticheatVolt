package com.sourcevolt.anticheatvolt.common.server;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketSendEvent;
import com.sourcevolt.anticheatvolt.api.impl.server.CompensatedWorld;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutBlockChange;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutCustomPayload;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutEntityTeleport;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutMultiBlockChange;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutUnloadChunk;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.deprecated.NPacketPlayOutChunkData;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.logger.Debug;

public class VoltPacketOutListener implements Listeners {

	@EventListener
	public void onPacketPreSend(PacketSendEvent e) {
		if(!e.hasPlayer())
			return;
		Player p = e.getPlayer();
		NPacket packet = (NPacket) e.getPacket();
		PacketType type = packet.getPacketType();
		if (type.equals(PacketType.Server.MAP_CHUNK)
				|| type.equals(PacketType.Server.MAP_CHUNK_BULK)) {
			CompensatedWorld w = p.getWorld();
			if (w == null) return;
			if (type.equals(PacketType.Server.MAP_CHUNK)
					&& packet instanceof NPacketPlayOutChunkData) {
				NPacketPlayOutChunkData chunkPacket = (NPacketPlayOutChunkData) packet;
				com.sourcevolt.anticheatvolt.api.block.data.ChunkData chunk = chunkPacket.chunk;
				com.sourcevolt.anticheatvolt.api.block.data.ChunkSnapshot snapshot =
						chunk == null ? null : chunk.getChunkSnapshot();
				if (snapshot != null) {
					long now = System.nanoTime();
					w.recordChunkSnapshot(snapshot, now);
					w.getReplicationHistory().recordChunkBoundary(w.getName(),
							chunk.chunkX, chunk.chunkZ, now);
				} else {
					w.getReplicationHistory().invalidateBlockHistory();
					if (chunk != null) w.invalidateChunkSnapshot(chunk.chunkX, chunk.chunkZ, System.nanoTime());
				}
			} else {
				// Bulk/legacy chunk packets do not expose a complete modern baseline.
				w.getReplicationHistory().invalidateBlockHistory();
			}
		} else if(type.equals(PacketType.Server.BLOCK_CHANGE)) {
			NPacketPlayOutBlockChange change = (NPacketPlayOutBlockChange) packet;
			CompensatedWorld w = p.getWorld();
			if (w == null) return;
			if (change.type == null) {
				// An unknown protocol state is a coverage gap. Do not let later
				// reach/rollback checks assume the compensated world is complete.
				w.getReplicationHistory().invalidateBlockHistory();
				w.invalidateChunkSnapshot(change.pos.getX() >> 4, change.pos.getZ() >> 4, System.nanoTime());
				return;
			}
			w.invalidateChunkSnapshot(change.pos.getX() >> 4, change.pos.getZ() >> 4, System.nanoTime());
			// A newly connected player can report a zero ping before the first
			// latency sample arrives; keep the compensation API's window valid.
			long compensationWindow = Math.max(1L, p.getPing());
			w.addTimingBlock(compensationWindow, change.type,
					change.pos.getX(), change.pos.getY(), change.pos.getZ());
		} else if(type.equals(PacketType.Server.MULTI_BLOCK_CHANGE)) {
			NPacketPlayOutMultiBlockChange change = (NPacketPlayOutMultiBlockChange) packet;
			CompensatedWorld w = p.getWorld();
			if (w == null) return;
			long compensationWindow = Math.max(1L, p.getPing());
			boolean incomplete = false;
			w.invalidateChunkSnapshot((int) change.chunkX, (int) change.chunkZ, System.nanoTime());
			for (java.util.Map.Entry<com.sourcevolt.anticheatvolt.api.block.BlockPosition,
					com.sourcevolt.anticheatvolt.api.item.Material> entry : change.blockStates.entrySet()) {
				com.sourcevolt.anticheatvolt.api.item.Material material = entry.getValue();
				if (material == null) {
					incomplete = true;
					continue;
				}
				com.sourcevolt.anticheatvolt.api.block.BlockPosition pos = entry.getKey();
				w.addTimingBlock(compensationWindow, material, pos.getX(), pos.getY(), pos.getZ());
			}
			if (incomplete) w.getReplicationHistory().invalidateBlockHistory();
		} else if(type.equals(PacketType.Server.UNLOAD_CHUNK)) {
			NPacketPlayOutUnloadChunk unload = (NPacketPlayOutUnloadChunk) packet;
			CompensatedWorld w = p.getWorld();
			if (w != null) {
				long now = System.nanoTime();
				w.invalidateChunkSnapshot(unload.x, unload.y, now);
				w.getReplicationHistory().recordChunkUnload(w.getName(), unload.x, unload.y, now);
			}
		} else if(type.equals(PacketType.Server.CUSTOM_PAYLOAD)) {
			NPacketPlayOutCustomPayload a = (NPacketPlayOutCustomPayload) packet;
			Adapter.getAdapter().debug(Debug.GENERAL, "Channel: " + a.channel);
		} else if(type.equals(PacketType.Server.ENTITY_TELEPORT)) {
			if(((NPacketPlayOutEntityTeleport) packet).entityId == p.getEntityId())
				VoltPlayer.getVoltPlayer(p).addInvincibilityTicks(5, "Teleport Accept"); // when in unloaded chunk
		} else if(type.equals(PacketType.Server.RESPAWN)) {
			VoltPlayer.getVoltPlayer(p).addInvincibilityTicks(5, "Respawn");
		}
	}
}
