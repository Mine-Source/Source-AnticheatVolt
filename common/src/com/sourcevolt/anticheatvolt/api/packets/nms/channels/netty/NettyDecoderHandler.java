package com.sourcevolt.anticheatvolt.api.packets.nms.channels.netty;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventManager;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketPreReceiveEvent;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketReceiveEvent;
import com.sourcevolt.anticheatvolt.api.packets.PacketDirection;
import com.sourcevolt.anticheatvolt.api.packets.PacketPreflightPolicy;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Version;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import io.netty.buffer.ByteBuf;
import io.netty.util.ReferenceCountUtil;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;

public class NettyDecoderHandler extends ChannelInboundHandlerAdapter {

	private static final int MAX_INSPECTED_PACKET_SIZE = 262_144;
	// Bound scheduler work when a client floods packets faster than Paper can inspect them.
	private static final int MAX_PENDING_INSPECTIONS = 512;
	private static final long MAX_PENDING_INSPECTION_BYTES = 1L * 1024L * 1024L;

	private final Player p;
	private final PacketDirection direction;
	private final Version version;
	private final VoltPlayer np;
	private final AtomicInteger pendingInspections = new AtomicInteger();
	private final AtomicLong pendingInspectionBytes = new AtomicLong();

	public NettyDecoderHandler(Player p, PacketDirection direction, Version version) {
		this.p = p;
		this.direction = direction;
		this.version = version;
		this.np = VoltPlayer.getVoltPlayer(p);
	}

	@Override
	public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
		// This callback runs on Netty's event loop. Do not query Bukkit-backed
		// player state or mutate the player pipeline through a platform adapter.
		// Channel teardown and the normal quit lifecycle own handler cleanup.
		NettyHandlerCommon.manageError(ctx, cause, "receiving");
	}

	public VoltPlayer getVoltPlayer() {
		return np;
	}

	@Override
	public void channelRead(ChannelHandlerContext ctx, Object obj) throws Exception {
		if (getVoltPlayer().isDisconnecting()) {
			ReferenceCountUtil.release(obj);
			return;
		}
		if (!(obj instanceof ByteBuf)) {
			super.channelRead(ctx, obj);
			return;
		}

		ByteBuf incoming = (ByteBuf) obj;
		int packetSize = incoming.readableBytes();
		// Do not duplicate or parse unexpectedly large payloads. The server's
		// own decoder remains responsible for accepting/rejecting the packet.
		if (packetSize > MAX_INSPECTED_PACKET_SIZE) {
			np.markPacketInspectionGap();
			super.channelRead(ctx, obj);
			return;
		}

		NPacket packet = null;
		try {
			// NettyHandlerCommon creates and releases its own serializer copy without
			// advancing this buffer's reader index. Avoid a second full ByteBuf copy.
			packet = NettyHandlerCommon.readPacketFromByteBuf(p, version, direction, incoming, "decode");
		} catch (Exception parserFailure) {
			np.markPacketInspectionGap();
			// Inspection is best-effort: an unsupported or malformed packet must
			// not be dropped merely because this anticheat cannot decode it.
			Adapter.getAdapter().debug(com.sourcevolt.anticheatvolt.universal.logger.Debug.BEHAVIOR,
					"Skipped packet inspection: " + parserFailure.getClass().getSimpleName());
		}
		if (packet == null) {
			np.markPacketInspectionGap();
		}

		// Only immutable packet fields are inspected here. Never call Bukkit,
		// query world/player state or schedule work from this Netty thread.
		if (direction == PacketDirection.CLIENT_TO_SERVER && packet != null
				&& !PacketPreflightPolicy.isAllowed(packet)) {
			Adapter.getAdapter().debug(com.sourcevolt.anticheatvolt.universal.logger.Debug.BEHAVIOR,
					"Rejected malformed inbound packet");
			np.markPacketInspectionGap();
			ReferenceCountUtil.release(obj);
			return;
		}

		// Forward the original buffer exactly once. The packet notification
		// below is an anticheat observation stage; gameplay policy checks run
		// on the entity scheduler and must not block the Netty event loop.
		super.channelRead(ctx, obj);
		if (packet != null) {
			// Consume on the ordered Netty stream so a delayed task cannot attach
			// the gap to a packet that preceded the dropped observation.
			boolean packetGapBefore = np.consumePacketInspectionGap();
			// Packet inspection is secondary to vanilla packet processing. Keep
			// the per-connection scheduler queue bounded so packet floods cannot
			// turn this observer into an unbounded memory/task backlog.
			int pending = pendingInspections.incrementAndGet();
			long pendingBytes = pendingInspectionBytes.addAndGet(packetSize);
			if (pending > MAX_PENDING_INSPECTIONS || pendingBytes > MAX_PENDING_INSPECTION_BYTES) {
				pendingInspections.decrementAndGet();
				pendingInspectionBytes.addAndGet(-packetSize);
				np.markPacketInspectionGap();
				return;
			}

			NPacket inspectedPacket = packet;
			AtomicBoolean completed = new AtomicBoolean();
			Runnable complete = () -> {
				if (completed.compareAndSet(false, true)) {
					pendingInspections.decrementAndGet();
					pendingInspectionBytes.addAndGet(-packetSize);
				}
			};
			try {
				Adapter.getAdapter().getScheduler().runEntity(p, () -> {
					try {
						if (np.isDisconnecting()) {
							return;
						}
						if (packetGapBefore) {
							np.addInvincibilityTicks(2, "Packet inspection gap");
						}
						PacketPreReceiveEvent event = new PacketPreReceiveEvent(inspectedPacket, p);
					EventManager.callEvent(event);
					// Cancellation is retained only as a legacy notification flag. This
					// observer runs after the original packet was forwarded, so it must
					// never suppress anticheat inspection of the packet itself.
					EventManager.callEvent(new PacketReceiveEvent(inspectedPacket, p));
				} finally {
					complete.run();
				}
				}, complete);
			} catch (Throwable schedulingFailure) {
				complete.run();
				np.markPacketInspectionGap();
				Adapter.getAdapter().debug(com.sourcevolt.anticheatvolt.universal.logger.Debug.BEHAVIOR,
						"Skipped packet inspection because entity scheduling failed: "
								+ schedulingFailure.getClass().getSimpleName());
			}
		}
	}
}
