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
		if(getNegativityPlayer().isDisconnecting())
			return; // cancel packets
		try {
			if (obj instanceof ByteBuf) {
				ByteBuf incoming = (ByteBuf) obj;
				// Do not duplicate or parse unexpectedly large payloads. The server's
				// own decoder remains responsible for accepting/rejecting the packet.
				if (incoming.readableBytes() > MAX_INSPECTED_PACKET_SIZE) {
					super.channelRead(ctx, obj);
					return;
				}
				ByteBuf msg = incoming.copy();
				try {
					NPacket packet = NettyHandlerCommon.readPacketFromByteBuf(p, version, direction, msg, "decode");
					super.channelRead(ctx, obj); // let other plugin/server manage it
					if (packet != null) {
						Adapter.getAdapter().getScheduler().runEntity(p, () -> {
							PacketPreReceiveEvent event = new PacketPreReceiveEvent(packet, p);
							EventManager.callEvent(event);
							if (event.isCancelled()) {
								return;
							}
						EventManager.callEvent(new PacketReceiveEvent(packet, p));
						});
					}
				} finally {
					msg.release();
				}
			} else
				super.channelRead(ctx, obj); 
		} catch (Throwable e) { // manage error myself to let everything continue
			NettyHandlerCommon.manageError(ctx, e, "internal receiving");
		}
	}
}
