package com.sourcevolt.anticheatvolt.api.packets.nms.channels.netty;

import java.io.IOException;
import java.nio.channels.ClosedChannelException;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.packets.PacketDirection;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketUnset;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Version;
import com.sourcevolt.anticheatvolt.universal.logger.LoggerAdapter;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;

public class NettyHandlerCommon {

	private static final Set<String> sentMessages = ConcurrentHashMap.newKeySet();
	private static final int MAX_RECORDED_PARSE_ERRORS = 4096;

	public static void manageError(ChannelHandlerContext ctx, Throwable cause, String source) {
		if (cause == null) {
			return;
		}
		String message = cause.getMessage();
		String localizedMessage = cause.getLocalizedMessage();
		if ((message != null && message.toLowerCase(Locale.ROOT).contains("connection reset by "))
				|| (localizedMessage != null && localizedMessage.toLowerCase(Locale.ROOT).contains("connection reset by "))) {
			return;
		}
		String causeName = cause.getClass().getName();
		if (causeName.contains("com.viaversion.viaversion.exception.CancelEncoderException")
				|| causeName.contains("com.viaversion.viaversion.exception.CancelDecoderException")) {
			return;
		}
		if (cause instanceof ClosedChannelException || cause instanceof IOException) {
			return;
		}
		if (ctx != null) {
			ctx.fireExceptionCaught(cause);
		}
	}

	/**
	 * Stable per-packet deduplication key. Never include parser exception details:
	 * malformed lengths and indexes are attacker-controlled and would bypass deduplication.
	 */
	static String parseErrorKey(int packetId, String packetType, PacketDirection direction, String versionName) {
		return packetId + "_" + String.valueOf(packetType) + "_" + direction.name() + "_" + versionName;
	}

	/**
	 * Read a packet from a buffer. The caller retains ownership of the supplied buffer.
	 */
	public static NPacket readPacketFromByteBuf(Player p, Version version, PacketDirection direction, ByteBuf buf, String comment) {
		if (p == null || version == null || direction == null || buf == null || !buf.isReadable()) {
			return null;
		}
		PacketSerializer serializer = new PacketSerializer(p, buf);
		final int encodedPacketLength = serializer.readableBytes();
		try {
			int packetId = serializer.readVarInt();
			NPacket packet = version.getNamedVersion().getPacket(direction, packetId);
			if (packet == null) {
				return null;
			}
			try {
				packet.read(serializer, version);
			} catch (IndexOutOfBoundsException e) {
				LoggerAdapter ada = Adapter.getAdapter().getLogger();
				String key = parseErrorKey(packetId, String.valueOf(packet.getPacketType()), direction, version.getName());
				if (sentMessages.size() >= MAX_RECORDED_PARSE_ERRORS) {
					sentMessages.clear();
				}
				if (sentMessages.add(key)) {
					ada.printError("Failed to inspect packet with ID " + packetId + " (" + (packet instanceof NPacketUnset ? ((NPacketUnset) packet).getPacketTypeCible() : packet.getPacketType())
							+ ") (" + direction.name() + " - " + comment + " - " + version.getName()
							+ ", encodedBytes=" + encodedPacketLength + ", readerIndex=" + serializer.readerIndex()
							+ ", remainingBytes=" + serializer.readableBytes() + ")", e);
				}
				return null;
			}
			return packet;
		} finally {
			serializer.release();
		}
	}
}
