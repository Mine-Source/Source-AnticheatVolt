package com.sourcevolt.anticheatvolt.api.packets.nms.channels.netty;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.packets.PacketDirection;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Version;
import com.sourcevolt.anticheatvolt.universal.multiVersion.PlayerVersionManager;

import io.netty.channel.Channel;

public abstract class NettyPacketListener {

	protected static String ENCODER_KEY = "encoder", DECODER_KEY = "decoder";
	protected static final String ENCODER_KEY_HANDLER = "encoder_negativity", DECODER_KEY_HANDLER = "decoder_negativity";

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
		if (channel == null)
			return; // not fully loaded
		removeChannel(channel, DECODER_KEY_HANDLER);
		removeChannel(channel, ENCODER_KEY_HANDLER);
		checked.remove(channel);
	}

	protected void addChannel(Player p) {
		Adapter ada = Adapter.getAdapter();
		Version version = ada.getServerVersion(); // now it seems ViaVersion do thing before us
		if(version.equals(Version.HIGHER) || version.equals(Version.LOWER)) {
			ada.getLogger().warn("Player " + p.getName() + " seems to login with unknow version, protocol: " + PlayerVersionManager.getPlayerProtocolVersion(p));
			NegativityPlayer.getNegativityPlayer(p).buggedVersion = true;
			return;
		}
		Channel channel = getChannel(p);
		if (channel == null) {
			return;
		}
		boolean hadChannel;
		synchronized (checked) {
			hadChannel = checked.contains(channel);
			checked.add(channel);
		}
		try {
			// Managing incoming packet (from player)
			channel.pipeline().addBefore(DECODER_KEY, DECODER_KEY_HANDLER, new NettyDecoderHandler(p, PacketDirection.CLIENT_TO_SERVER, version));

			// Managing outgoing packet (to the player)
			channel.pipeline().addBefore(ENCODER_KEY, ENCODER_KEY_HANDLER, new NettyEncoderHandler(p, PacketDirection.SERVER_TO_CLIENT, version));
		} catch (NoSuchElementException exc) {
			if (!p.isOnline())
				return; // ignore, just left
			// appear when the player's channel isn't accessible because of reload.
			ada.getLogger().warn("Please, don't use reload, this can produce some problem. Currently, " + p.getName()
					+ " isn't fully checked because of that. More details: " + exc.getMessage() + " (NoSuchElementException)." + (!hadChannel ? "Trying again ..." : ""));
			if(!hadChannel)
				Adapter.getAdapter().getScheduler().runEntityDelayed(p, () -> addChannel(p), 10);
		} catch (IllegalArgumentException exc) {
			if (exc.getMessage().contains("Duplicate handler")) {
				removeChannel(channel, DECODER_KEY_HANDLER);
				removeChannel(channel, ENCODER_KEY_HANDLER);
				addChannel(p);
			} else
				ada.getLogger().error("Error while loading Packet channel. " + exc.getMessage() + ". Please, prefer restart than reload.");
		} catch (Exception exc) {
			exc.printStackTrace();
		}
	}

	public abstract Channel getChannel(Player p);

	private void removeChannel(Channel c, String key) {
		if (c.pipeline() != null && c.pipeline().get(key) != null)
			c.pipeline().remove(key);
	}
}
