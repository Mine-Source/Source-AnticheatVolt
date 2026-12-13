package com.sourcevolt.anticheatvolt.api.packets.nms.channels.netty;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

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
	private static final int MAX_PENDING_INSPECTIONS = 512;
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
					invalidateReplicationCoverage(packetTimestampNanos);
				} else {
				ByteBuf msg = ((ByteBuf) obj).copy();
				int pending = pendingInspections.incrementAndGet();
				long pendingBytes = pendingInspectionBytes.addAndGet(packetSize);
				long globalPendingBytes = GLOBAL_PENDING_INSPECTION_BYTES.addAndGet(packetSize);
				if (pending > MAX_PENDING_INSPECTIONS || pendingBytes > MAX_PENDING_INSPECTION_BYTES
						|| globalPendingBytes > MAX_GLOBAL_PENDING_INSPECTION_BYTES) {
					if (serverToClient) BUDGET_DROPPED_SERVER_TO_CLIENT_PACKETS.incrementAndGet();
					pendingInspections.decrementAndGet();
					pendingInspectionBytes.addAndGet(-packetSize);
					GLOBAL_PENDING_INSPECTION_BYTES.addAndGet(-packetSize);
					msg.release();
					invalidateReplicationCoverage(packetTimestampNanos);
				} else {
					AtomicBoolean completed = new AtomicBoolean();
					Runnable release = () -> {
						if (completed.compareAndSet(false, true)) {
							pendingInspections.decrementAndGet();
							pendingInspectionBytes.addAndGet(-packetSize);
							GLOBAL_PENDING_INSPECTION_BYTES.addAndGet(-packetSize);
							msg.release();
						}
					};
					try {
						Adapter.getAdapter().getScheduler().runEntity(p, () -> {
							try {
								if (np.isDisconnecting()) {
									return;
								}
							NPacket packet = NettyHandlerCommon.readPacketFromByteBuf(p, version, direction, msg, "encode");
								if (packet == null && serverToClient) UNDECODED_SERVER_TO_CLIENT_PACKETS.incrementAndGet();
								if (packet != null) {
									EventManager.callEvent(new PacketSendEvent(packet, p, packetTimestampNanos));
								}
							} catch (Exception e) {
								if (serverToClient) DECODE_FAILED_SERVER_TO_CLIENT_PACKETS.incrementAndGet();
								Adapter.getAdapter().getLogger().printError("Failed to read packet and call event", e);
								invalidateReplicationCoverageOnEntityThread(packetTimestampNanos);
							} finally {
								release.run();
							}
						}, release);
					} catch (Throwable schedulingError) {
						release.run();
						throw schedulingError;
					}
				}
				}
			}
		} catch (Throwable e) { // manage error myself to let everything continue
			invalidateReplicationCoverage(packetTimestampNanos);
			NettyHandlerCommon.manageError(ctx, e, "internal sending");
		}
		super.write(ctx, obj, promise); // let server manage it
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
