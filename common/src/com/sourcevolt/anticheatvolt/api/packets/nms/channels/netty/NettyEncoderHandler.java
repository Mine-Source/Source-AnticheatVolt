package com.sourcevolt.anticheatvolt.api.packets.nms.channels.netty;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.ConcurrentLinkedQueue;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventManager;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketSendEvent;
import com.sourcevolt.anticheatvolt.api.packets.PacketDirection;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Version;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;

public class NettyEncoderHandler extends ChannelOutboundHandlerAdapter {

	private static final int MAX_INSPECTED_PACKET_SIZE = 3 * 1024 * 1024;
	private static final int MAX_PENDING_INSPECTIONS = 2_048;
	private static final int MAX_PACKETS_PER_DRAIN = 16;
	private static final long MAX_PENDING_INSPECTION_BYTES = 16L * 1024L * 1024L;
	private static final long MAX_GLOBAL_PENDING_INSPECTION_BYTES = 128L * 1024L * 1024L;
	private static final AtomicLong GLOBAL_PENDING_INSPECTION_BYTES = new AtomicLong();
	private static final AtomicLong OVERSIZED_SERVER_TO_CLIENT_PACKETS = new AtomicLong();
	private static final AtomicLong BUDGET_DROPPED_SERVER_TO_CLIENT_PACKETS = new AtomicLong();
	private static final AtomicLong UNDECODED_SERVER_TO_CLIENT_PACKETS = new AtomicLong();
	private static final AtomicLong DECODE_FAILED_SERVER_TO_CLIENT_PACKETS = new AtomicLong();
	private static final AtomicLong LARGEST_SERVER_TO_CLIENT_PACKET_BYTES = new AtomicLong();

	public static long getOversizedServerToClientPackets() { return OVERSIZED_SERVER_TO_CLIENT_PACKETS.get(); }
	public static long getBudgetDroppedServerToClientPackets() { return BUDGET_DROPPED_SERVER_TO_CLIENT_PACKETS.get(); }
	public static long getUndecodedServerToClientPackets() { return UNDECODED_SERVER_TO_CLIENT_PACKETS.get(); }
	public static long getDecodeFailedServerToClientPackets() { return DECODE_FAILED_SERVER_TO_CLIENT_PACKETS.get(); }
	public static long getLargestServerToClientPacketBytes() { return LARGEST_SERVER_TO_CLIENT_PACKET_BYTES.get(); }

	private final Player p;
	private final PacketDirection direction;
	private final Version version;
	private final VoltPlayer np;
	private final java.util.concurrent.atomic.AtomicInteger pendingInspections = new java.util.concurrent.atomic.AtomicInteger();
	private final AtomicLong pendingInspectionBytes = new AtomicLong();
	private final ConcurrentLinkedQueue<PendingPacket> inspectionQueue = new ConcurrentLinkedQueue<>();
	private final AtomicBoolean drainScheduled = new AtomicBoolean();
	
	public NettyEncoderHandler(Player p, PacketDirection direction, Version version) {
		this.p = p;
		this.direction = direction;
		this.version = version;
		this.np = VoltPlayer.getVoltPlayer(p);
	}
	
	@Override
	public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
		// Netty callbacks must not query Bukkit-backed player state. The
		// channel/quit lifecycle is responsible for removing these handlers.
		NettyHandlerCommon.manageError(ctx, cause, "sending");
	}
	
	public VoltPlayer getVoltPlayer() {
		return np;
	}

	@Override
	public void write(ChannelHandlerContext ctx, Object obj, ChannelPromise promise) throws Exception {
		long packetTimestampNanos = System.nanoTime();
		try {
			if (obj instanceof ByteBuf) {
				int packetSize = ((ByteBuf) obj).readableBytes();
				boolean serverToClient = direction == PacketDirection.SERVER_TO_CLIENT;
				if (serverToClient) LARGEST_SERVER_TO_CLIENT_PACKET_BYTES.accumulateAndGet(packetSize, Math::max);
				if (packetSize > MAX_INSPECTED_PACKET_SIZE) {
					if (serverToClient) OVERSIZED_SERVER_TO_CLIENT_PACKETS.incrementAndGet();
					enqueueInvalidationMarker(packetTimestampNanos, serverToClient);
				} else {
					ByteBuf copy = ((ByteBuf) obj).copy();
					int pending = pendingInspections.incrementAndGet();
					long pendingBytes = pendingInspectionBytes.addAndGet(packetSize);
					long globalPendingBytes = GLOBAL_PENDING_INSPECTION_BYTES.addAndGet(packetSize);
					if (pending > MAX_PENDING_INSPECTIONS || pendingBytes > MAX_PENDING_INSPECTION_BYTES
							|| globalPendingBytes > MAX_GLOBAL_PENDING_INSPECTION_BYTES) {
						if (serverToClient) BUDGET_DROPPED_SERVER_TO_CLIENT_PACKETS.incrementAndGet();
						pendingInspections.decrementAndGet();
						pendingInspectionBytes.addAndGet(-packetSize);
						GLOBAL_PENDING_INSPECTION_BYTES.addAndGet(-packetSize);
						copy.release();
						enqueueInvalidationMarker(packetTimestampNanos, serverToClient);
					} else {
						inspectionQueue.add(new PendingPacket(copy, packetTimestampNanos, packetSize, serverToClient, false));
						scheduleInspectionDrain();
					}
				}
			}
		} catch (Throwable e) {
			try {
				enqueueInvalidationMarker(packetTimestampNanos, direction == PacketDirection.SERVER_TO_CLIENT);
			} catch (Throwable markerError) {
				invalidateReplicationCoverage(packetTimestampNanos);
			}
			NettyHandlerCommon.manageError(ctx, e, "internal sending");
		}
		super.write(ctx, obj, promise);
	}

	/**
	 * Drain one player's outbound packet copies in Netty write order. Scheduling
	 * one task per packet can reorder a large chunk baseline behind later block
	 * updates on entity schedulers; a single FIFO drain preserves the protocol
	 * history order while still keeping Bukkit-backed decoding on the entity thread.
	 */
	private void scheduleInspectionDrain() {
		if (!drainScheduled.compareAndSet(false, true)) return;
		try {
			Adapter.getAdapter().getScheduler().runEntity(p, this::drainInspectionQueue, this::onInspectionDrainCancelled);
		} catch (Throwable schedulingError) {
			drainScheduled.set(false);
			discardQueuedInspections();
			invalidateReplicationCoverage(System.nanoTime());
			throw schedulingError;
		}
	}

	private void drainInspectionQueue() {
		int processed = 0;
		try {
			while (processed < MAX_PACKETS_PER_DRAIN) {
				PendingPacket pending = inspectionQueue.poll();
				if (pending == null) break;
				try {
					if (np.isDisconnecting()) {
						discardQueuedInspections();
						break;
					}
					if (pending.invalidateOnly) {
						invalidateReplicationCoverageOnEntityThread(pending.timestampNanos);
					} else {
						NPacket packet = NettyHandlerCommon.readPacketFromByteBuf(
								p, version, direction, pending.buffer, "encode");
						if (packet == null && pending.serverToClient) {
							UNDECODED_SERVER_TO_CLIENT_PACKETS.incrementAndGet();
							invalidateReplicationCoverageOnEntityThread(pending.timestampNanos);
						}
						if (packet != null) {
							EventManager.callEvent(new PacketSendEvent(packet, p, pending.timestampNanos));
						}
					}
				} catch (Exception e) {
					if (pending.serverToClient) DECODE_FAILED_SERVER_TO_CLIENT_PACKETS.incrementAndGet();
					Adapter.getAdapter().getLogger().printError("Failed to read packet and call event", e);
					invalidateReplicationCoverageOnEntityThread(pending.timestampNanos);
				} finally {
					releaseInspection(pending);
				}
				processed++;
			}
		} finally {
			drainScheduled.set(false);
			if (!inspectionQueue.isEmpty() && !np.isDisconnecting()) scheduleInspectionDrain();
		}
	}

	private void onInspectionDrainCancelled() {
		discardQueuedInspections();
		drainScheduled.set(false);
		if (!inspectionQueue.isEmpty() && !np.isDisconnecting()) scheduleInspectionDrain();
	}

	private void discardQueuedInspections() {
		PendingPacket pending;
		while ((pending = inspectionQueue.poll()) != null) releaseInspection(pending);
	}

	private void enqueueInvalidationMarker(long timestampNanos, boolean serverToClient) {
		int pending = pendingInspections.incrementAndGet();
		if (pending > MAX_PENDING_INSPECTIONS) {
			pendingInspections.decrementAndGet();
			discardQueuedInspections();
			invalidateReplicationCoverage(timestampNanos);
			return;
		}
		inspectionQueue.add(new PendingPacket(null, timestampNanos, 0, serverToClient, true));
		scheduleInspectionDrain();
	}

	private void releaseInspection(PendingPacket pending) {
		pendingInspections.decrementAndGet();
		pendingInspectionBytes.addAndGet(-pending.packetSize);
		GLOBAL_PENDING_INSPECTION_BYTES.addAndGet(-pending.packetSize);
		if (pending.buffer != null) pending.buffer.release();
	}

	private static final class PendingPacket {
		private final ByteBuf buffer;
		private final long timestampNanos;
		private final int packetSize;
		private final boolean serverToClient;
		private final boolean invalidateOnly;

		private PendingPacket(ByteBuf buffer, long timestampNanos, int packetSize,
				boolean serverToClient, boolean invalidateOnly) {
			this.buffer = buffer;
			this.timestampNanos = timestampNanos;
			this.packetSize = packetSize;
			this.serverToClient = serverToClient;
			this.invalidateOnly = invalidateOnly;
		}
	}

	/**
	 * Packet inspection is intentionally bounded. If a packet is skipped or
	 * cannot be decoded, invalidate historical world coverage on the player's
	 * entity scheduler rather than letting a stale chunk baseline survive.
	 */
	private void invalidateReplicationCoverage(long timestampNanos) {
		try {
			Adapter.getAdapter().getScheduler().runEntity(p,
					() -> invalidateReplicationCoverageOnEntityThread(timestampNanos), () -> {});
		} catch (Throwable ignored) {
			// The normal packet path must never be blocked by a failed diagnostic task.
		}
	}

	private void invalidateReplicationCoverageOnEntityThread(long timestampNanos) {
		if (np.isDisconnecting()) return;
		com.sourcevolt.anticheatvolt.api.impl.server.CompensatedWorld world = p.getWorld();
		if (world == null) return;
		world.getReplicationHistory().invalidateBlockHistory(timestampNanos);
		world.invalidateAllChunkSnapshots(timestampNanos);
	}
}
