package com.sourcevolt.anticheatvolt.api.packets.nms.channels.netty;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventManager;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketPreReceiveEvent;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketReceiveEvent;
import com.sourcevolt.anticheatvolt.api.packets.PacketDirection;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Version;

import io.netty.buffer.ByteBuf;
import io.netty.util.ReferenceCountUtil;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;

public class NettyDecoderHandler extends ChannelInboundHandlerAdapter {

	private static final int MAX_INSPECTED_PACKET_SIZE = 2_097_152;

	private final Player p;
	private final PacketDirection direction;
	private final Version version;
	private final NegativityPlayer np;

	public NettyDecoderHandler(Player p, PacketDirection direction, Version version) {
		this.p = p;
		this.direction = direction;
		this.version = version;
		this.np = NegativityPlayer.getNegativityPlayer(p);
	}

	@Override
	public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
		if(!p.isOnline()) {
			NettyPacketListener.getInstance().left(p);
			return;
		}
		NettyHandlerCommon.manageError(ctx, cause, "receiving");
	}
	
	public NegativityPlayer getNegativityPlayer() {
		return np;
	}

	@Override
	public void channelRead(ChannelHandlerContext ctx, Object obj) throws Exception {
		if (getNegativityPlayer().isDisconnecting()) {
			ReferenceCountUtil.release(obj);
			return;
		}
		if (!(obj instanceof ByteBuf)) {
			super.channelRead(ctx, obj);
			return;
		}

		ByteBuf incoming = (ByteBuf) obj;
		// Do not duplicate or parse unexpectedly large payloads. The server's
		// own decoder remains responsible for accepting/rejecting the packet.
		if (incoming.readableBytes() > MAX_INSPECTED_PACKET_SIZE) {
			super.channelRead(ctx, obj);
			return;
		}

		NPacket packet = null;
		ByteBuf inspectionCopy = incoming.copy();
		try {
			try {
				packet = NettyHandlerCommon.readPacketFromByteBuf(p, version, direction, inspectionCopy, "decode");
			} catch (Exception parserFailure) {
				// Inspection is best-effort: an unsupported or malformed packet must
				// not be dropped merely because this anticheat cannot decode it.
				Adapter.getAdapter().debug(com.sourcevolt.anticheatvolt.universal.logger.Debug.BEHAVIOR,
						"Skipped packet inspection for " + p.getName() + ": " + parserFailure.getClass().getSimpleName());
			}
		} finally {
			inspectionCopy.release();
		}

		// Forward the original buffer exactly once, independently of inspection.
		super.channelRead(ctx, obj);
		if (packet != null) {
			NPacket inspectedPacket = packet;
			Adapter.getAdapter().getScheduler().runEntity(p, () -> {
				PacketPreReceiveEvent event = new PacketPreReceiveEvent(inspectedPacket, p);
				EventManager.callEvent(event);
				if (!event.isCancelled()) {
					EventManager.callEvent(new PacketReceiveEvent(inspectedPacket, p));
				}
			});
		}
	}
}
