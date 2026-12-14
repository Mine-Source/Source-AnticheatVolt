package com.sourcevolt.anticheatvolt.common.server;

import java.util.concurrent.atomic.AtomicLong;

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
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutEntityPositionSync;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutExplosion;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutMultiBlockChange;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutUnloadChunk;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.deprecated.NPacketPlayOutChunkData;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.logger.Debug;

public class VoltPacketOutListener implements Listeners {
	private static final AtomicLong CHUNK_PACKETS_SEEN = new AtomicLong();
	private static final AtomicLong CHUNK_SNAPSHOTS_RECORDED = new AtomicLong();
	private static final AtomicLong CHUNK_SNAPSHOTS_MISSING = new AtomicLong();
	private static final AtomicLong CHUNK_BULK_OR_UNSUPPORTED = new AtomicLong();
	private static final AtomicLong BLOCK_CHANGE_PACKETS_SEEN = new AtomicLong();
	private static final AtomicLong MULTI_BLOCK_CHANGE_PACKETS_SEEN = new AtomicLong();
	private static final AtomicLong BLOCK_STATE_UPDATES_RECORDED = new AtomicLong();
	private static volatile String LAST_BLOCK_STATE_UPDATE = "none";

	public static long getChunkPacketsSeen() { return CHUNK_PACKETS_SEEN.get(); }
	public static long getChunkSnapshotsRecorded() { return CHUNK_SNAPSHOTS_RECORDED.get(); }
	public static long getChunkSnapshotsMissing() { return CHUNK_SNAPSHOTS_MISSING.get(); }
	public static long getChunkBulkOrUnsupported() { return CHUNK_BULK_OR_UNSUPPORTED.get(); }
	public static long getBlockChangePacketsSeen() { return BLOCK_CHANGE_PACKETS_SEEN.get(); }
	public static long getMultiBlockChangePacketsSeen() { return MULTI_BLOCK_CHANGE_PACKETS_SEEN.get(); }
	public static long getBlockStateUpdatesRecorded() { return BLOCK_STATE_UPDATES_RECORDED.get(); }
	public static String getLastBlockStateUpdate() { return LAST_BLOCK_STATE_UPDATE; }

	private static void recordBlockStateUpdate(Player player, int x, int y, int z, int stateId, long timestamp) {
		BLOCK_STATE_UPDATES_RECORDED.incrementAndGet();
		LAST_BLOCK_STATE_UPDATE = player.getName() + "@" + x + "," + y + "," + z
				+ "=stateId:" + stateId + "@" + timestamp;
	}

	@EventListener
	public void onPacketPreSend(PacketSendEvent e) {
		if(!e.hasPlayer())
			return;
		Player p = e.getPlayer();
		CompensatedWorld currentWorld = p.getWorld();
		if (currentWorld != null && e.getTimestampNanos() < currentWorld.getWorldSessionStartedAtNanos()) {
			// A delayed inspection from the previous world session must never
			// contaminate the newly created per-viewer world history.
			return;
		}
		NPacket packet = (NPacket) e.getPacket();
		PacketType type = packet.getPacketType();
		if (type.equals(PacketType.Server.MAP_CHUNK)
				|| type.equals(PacketType.Server.MAP_CHUNK_BULK)) {
			CHUNK_PACKETS_SEEN.incrementAndGet();
			CompensatedWorld w = p.getWorld();
			if (w == null) return;
			if (type.equals(PacketType.Server.MAP_CHUNK)
					&& packet instanceof NPacketPlayOutChunkData) {
				NPacketPlayOutChunkData chunkPacket = (NPacketPlayOutChunkData) packet;
				com.sourcevolt.anticheatvolt.api.block.data.ChunkData chunk = chunkPacket.chunk;
				com.sourcevolt.anticheatvolt.api.block.data.ChunkSnapshot snapshot =
						chunk == null ? null : chunk.getChunkSnapshot();
				if (snapshot != null) {
					CHUNK_SNAPSHOTS_RECORDED.incrementAndGet();
					long now = e.getTimestampNanos();
					w.recordChunkSnapshot(snapshot, now);
					w.getReplicationHistory().recordChunkBoundary(w.getName(),
							chunk.chunkX, chunk.chunkZ, now);
				} else {
					CHUNK_SNAPSHOTS_MISSING.incrementAndGet();
					w.getReplicationHistory().invalidateBlockHistory(e.getTimestampNanos());
					if (chunk != null) {
						w.invalidateChunkSnapshot(chunk.chunkX, chunk.chunkZ, e.getTimestampNanos());
					} else {
						// Without chunk coordinates the affected viewer coverage is unknown.
						w.invalidateAllChunkSnapshots(e.getTimestampNanos());
					}
				}
			} else {
				CHUNK_BULK_OR_UNSUPPORTED.incrementAndGet();
				// Bulk/legacy chunk packets may replace arbitrary client chunks;
				// none of the previously decoded modern baselines remain provable.
				w.getReplicationHistory().invalidateBlockHistory(e.getTimestampNanos());
				w.invalidateAllChunkSnapshots(e.getTimestampNanos());
			}
		} else if(type.equals(PacketType.Server.BLOCK_CHANGE)) {
			BLOCK_CHANGE_PACKETS_SEEN.incrementAndGet();
			CompensatedWorld w = p.getWorld();
			if (w == null) return;
			if (!(packet instanceof NPacketPlayOutBlockChange change) || change.pos == null) {
				w.invalidateAllChunkSnapshots(e.getTimestampNanos());
				w.getReplicationHistory().invalidateBlockHistory(e.getTimestampNanos());
				return;
			}
			long now = e.getTimestampNanos();
			if (change.stateId >= 0L && change.stateId <= Integer.MAX_VALUE) {
				w.recordBlockStateChange(change.pos.getX(), change.pos.getY(), change.pos.getZ(),
						(int) change.stateId, now);
				recordBlockStateUpdate(p, change.pos.getX(), change.pos.getY(), change.pos.getZ(),
						(int) change.stateId, now);
			} else {
				w.invalidateChunkSnapshot(change.pos.getX() >> 4, change.pos.getZ() >> 4, now);
			}
			if (change.type == null) {
				// Preserve the exact protocol ID when possible, but invalidate the
				// material/BlockData journal because this registry cannot resolve it.
				w.getReplicationHistory().invalidateBlockHistory(now);
				return;
			}
			// A newly connected player can report a zero ping before the first
			// latency sample arrives; keep the compensation API's window valid.
			long compensationWindow = Math.max(1L, p.getPing());
			w.addTimingBlock(compensationWindow, change.type,
					change.pos.getX(), change.pos.getY(), change.pos.getZ());
		} else if(type.equals(PacketType.Server.MULTI_BLOCK_CHANGE)) {
			MULTI_BLOCK_CHANGE_PACKETS_SEEN.incrementAndGet();
			CompensatedWorld w = p.getWorld();
			if (w == null) return;
			if (!(packet instanceof NPacketPlayOutMultiBlockChange change)
					|| change.blockStateIds == null || change.blockStates == null) {
				w.invalidateAllChunkSnapshots(e.getTimestampNanos());
				w.getReplicationHistory().invalidateBlockHistory(e.getTimestampNanos());
				return;
			}
			long compensationWindow = Math.max(1L, p.getPing());
			boolean incomplete = false;
			long now = e.getTimestampNanos();
			for (java.util.Map.Entry<com.sourcevolt.anticheatvolt.api.block.BlockPosition, Integer> state
					: change.blockStateIds.entrySet()) {
				com.sourcevolt.anticheatvolt.api.block.BlockPosition pos = state.getKey();
				Integer stateId = state.getValue();
				if (pos == null || stateId == null || stateId < 0
						|| Math.floorDiv(pos.getX(), 16) != (int) change.chunkX
						|| Math.floorDiv(pos.getZ(), 16) != (int) change.chunkZ) {
					incomplete = true;
					continue;
				}
				w.recordBlockStateChange(pos.getX(), pos.getY(), pos.getZ(), stateId, now);
				recordBlockStateUpdate(p, pos.getX(), pos.getY(), pos.getZ(), stateId, now);
			}
			if (change.blockStateIds.size() != change.blockStates.size()) {
				incomplete = true;
				w.invalidateChunkSnapshot((int) change.chunkX, (int) change.chunkZ, now);
			}
			for (java.util.Map.Entry<com.sourcevolt.anticheatvolt.api.block.BlockPosition,
					com.sourcevolt.anticheatvolt.api.item.Material> entry : change.blockStates.entrySet()) {
				com.sourcevolt.anticheatvolt.api.block.BlockPosition pos = entry.getKey();
				com.sourcevolt.anticheatvolt.api.item.Material material = entry.getValue();
				// The protocol state ID is authoritative even when this server
				// registry cannot resolve it to a Material. Keep the exact viewer
				// snapshot and skip only the legacy material compensation below.
				if (pos == null
						|| Math.floorDiv(pos.getX(), 16) != (int) change.chunkX
						|| Math.floorDiv(pos.getZ(), 16) != (int) change.chunkZ) {
					incomplete = true;
				}
			}
			if (incomplete) {
				w.invalidateChunkSnapshot((int) change.chunkX, (int) change.chunkZ, now);
				w.getReplicationHistory().invalidateBlockHistory(now);
				return;
			}
			// Apply temporary material compensation only after the entire packet
			// has passed validation; a partial packet must not create partial overlays.
			for (java.util.Map.Entry<com.sourcevolt.anticheatvolt.api.block.BlockPosition,
					com.sourcevolt.anticheatvolt.api.item.Material> entry : change.blockStates.entrySet()) {
				com.sourcevolt.anticheatvolt.api.block.BlockPosition pos = entry.getKey();
				com.sourcevolt.anticheatvolt.api.item.Material material = entry.getValue();
				if (material != null) {
					w.addTimingBlock(compensationWindow, material, pos.getX(), pos.getY(), pos.getZ());
				}
			}
		} else if(type.equals(PacketType.Server.EXPLOSION)) {
			CompensatedWorld w = p.getWorld();
			if (w == null) return;
			if (!(packet instanceof NPacketPlayOutExplosion explosion) || explosion.affectedBlocks == null) {
				w.invalidateAllChunkSnapshots(e.getTimestampNanos());
				w.getReplicationHistory().invalidateBlockHistory(e.getTimestampNanos());
				return;
			}
			long now = e.getTimestampNanos();
			// Older explosion packets carry the exact affected block list; the
			// 1.21.8+ packet no longer does and relies on ordinary block updates.
			for (com.sourcevolt.anticheatvolt.api.block.BlockPosition pos : explosion.affectedBlocks) {
				if (pos == null) {
					w.invalidateAllChunkSnapshots(now);
					w.getReplicationHistory().invalidateBlockHistory(now);
					return;
				}
				w.recordBlockStateChange(pos.getX(), pos.getY(), pos.getZ(), 0, now);
			}
		} else if(type.equals(PacketType.Server.UNLOAD_CHUNK)) {
			CompensatedWorld w = p.getWorld();
			if (w != null && packet instanceof NPacketPlayOutUnloadChunk unload) {
				long now = e.getTimestampNanos();
				w.invalidateChunkSnapshot(unload.x, unload.y, now);
				w.getReplicationHistory().recordChunkUnload(w.getName(), unload.x, unload.y, now);
			} else if (w != null) {
				long now = e.getTimestampNanos();
				w.invalidateAllChunkSnapshots(now);
				w.getReplicationHistory().invalidateBlockHistory(now);
			}
		} else if(type.equals(PacketType.Server.CUSTOM_PAYLOAD)) {
			if (packet instanceof NPacketPlayOutCustomPayload a) {
				Adapter.getAdapter().debug(Debug.GENERAL, "Channel: " + a.channel);
			}
		} else if(type.equals(PacketType.Server.ENTITY_TELEPORT)) {
			if (packet instanceof NPacketPlayOutEntityTeleport teleport
					&& teleport.entityId == p.getEntityId())
				VoltPlayer.getVoltPlayer(p).addInvincibilityTicks(5, "Teleport Accept"); // when in unloaded chunk
		} else if(type.equals(PacketType.Server.ENTITY_POSITION_SYNC)) {
			if (packet instanceof NPacketPlayOutEntityPositionSync sync
					&& sync.entityId == p.getEntityId())
				VoltPlayer.getVoltPlayer(p).addInvincibilityTicks(5, "Entity Position Sync");
		} else if(type.equals(PacketType.Server.RESPAWN)) {
			VoltPlayer.getVoltPlayer(p).addInvincibilityTicks(5, "Respawn");
		}
	}
}
