package com.sourcevolt.anticheatvolt.api.packets.nms.channels.netty;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.packets.PacketDirection;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Version;
import com.sourcevolt.anticheatvolt.universal.multiVersion.PlayerVersionManager;

import io.netty.channel.Channel;

public abstract class NettyPacketListener {

	protected static String ENCODER_KEY = "encoder", DECODER_KEY = "decoder";
	protected static final String ENCODER_KEY_HANDLER = "encoder_sourceanticheatvolt", DECODER_KEY_HANDLER = "decoder_sourceanticheatvolt";

	private static NettyPacketListener instance;

	public static NettyPacketListener getInstance() {
		return instance;
	}

	public final List<Channel> checked = Collections.synchronizedList(new ArrayList<>());

	public NettyPacketListener() {
		instance = this;
	}

	public void join(Player p) {
		addChannel(p);
	}

	public void left(Player p) {
		Channel channel = getChannel(p);
		if (channel == null) {
			return;
		}
		removeChannel(channel, DECODER_KEY_HANDLER);
		removeChannel(channel, ENCODER_KEY_HANDLER);
		checked.remove(channel);
	}

	protected void addChannel(Player p) {
		if (p == null || !p.isOnline()) {
			return;
		}
		Adapter ada = Adapter.getAdapter();
		Version version = ada.getServerVersion();
		if (version.equals(Version.HIGHER) || version.equals(Version.LOWER)) {
			ada.getLogger().warn("Player " + p.getName() + " seems to login with unknow version, protocol: " + PlayerVersionManager.getPlayerProtocolVersion(p));
			VoltPlayer.getVoltPlayer(p).buggedVersion = true;
			return;
		}
		Channel channel = getChannel(p);
		if (channel == null || !channel.isOpen()) {
			return;
		}

		synchronized (checked) {
			if (checked.contains(channel)) {
				return;
			}
			// A previous partial install must not leave a duplicate handler behind.
			if (channel.pipeline().get(DECODER_KEY_HANDLER) != null || channel.pipeline().get(ENCODER_KEY_HANDLER) != null) {
				removeChannel(channel, DECODER_KEY_HANDLER);
				removeChannel(channel, ENCODER_KEY_HANDLER);
			}
			try {
				channel.pipeline().addBefore(DECODER_KEY, DECODER_KEY_HANDLER,
						new NettyDecoderHandler(p, PacketDirection.CLIENT_TO_SERVER, version));
				channel.pipeline().addBefore(ENCODER_KEY, ENCODER_KEY_HANDLER,
						new NettyEncoderHandler(p, PacketDirection.SERVER_TO_CLIENT, version));
				checked.add(channel);
			} catch (NoSuchElementException exc) {
				removeChannel(channel, DECODER_KEY_HANDLER);
				removeChannel(channel, ENCODER_KEY_HANDLER);
				if (!p.isOnline()) {
					return;
				}
				ada.getLogger().warn("Please, don't use reload, this can produce some problem. Currently, " + p.getName()
						+ " isn't fully checked because of that. More details: " + exc.getMessage() + " (NoSuchElementException). Trying again ...");
				ada.getScheduler().runEntityDelayed(p, () -> addChannel(p), 10);
			} catch (IllegalArgumentException exc) {
				removeChannel(channel, DECODER_KEY_HANDLER);
				removeChannel(channel, ENCODER_KEY_HANDLER);
				if (!p.isOnline()) {
					return;
				}
				ada.getLogger().error("Could not install packet handlers for " + p.getName() + ": " + exc.getMessage());
			} catch (Exception exc) {
				removeChannel(channel, DECODER_KEY_HANDLER);
				removeChannel(channel, ENCODER_KEY_HANDLER);
				ada.getLogger().printError("Could not install packet handlers for " + p.getName(), exc);
			}
		}
	}

	public abstract Channel getChannel(Player p);

	private void removeChannel(Channel c, String key) {
		if (c != null && c.pipeline() != null && c.pipeline().get(key) != null) {
			c.pipeline().remove(key);
		}
	}
}
