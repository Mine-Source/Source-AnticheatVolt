package com.sourcevolt.anticheatvolt.bungee.integrations;

import java.util.UUID;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventManager;
import com.sourcevolt.anticheatvolt.api.events.channel.ProxyChannelNegativityMessageEvent;
import com.sourcevolt.anticheatvolt.bungee.BungeeNegativity;
import com.sourcevolt.anticheatvolt.bungee.impl.entity.BungeePlayer;
import com.sourcevolt.anticheatvolt.bungee.impl.entity.RedisBungeePlayer;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.logger.Debug;
import com.sourcevolt.anticheatvolt.universal.multiproxy.MultiProxy;
import com.sourcevolt.anticheatvolt.universal.multiproxy.MultiProxyManager;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.NegativityMessage;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.NegativityMessagesManager;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.RedisNegativityMessage;
import com.imaginarycode.minecraft.redisbungee.RedisBungee;
import com.imaginarycode.minecraft.redisbungee.events.PubSubMessageEvent;

import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.event.EventHandler;

public class RedisSupport implements Listener, MultiProxy {

	private static final String REDIS_CHANNEL = "NEGATIVITY_MESSAGES";

	public static void load(BungeeNegativity pl) {
		RedisBungee.getApi().registerPubSubChannels(REDIS_CHANNEL);
		RedisSupport rs = new RedisSupport();
		pl.getProxy().getPluginManager().registerListener(pl, rs);
		MultiProxyManager.setMultiProxy(rs);
	}

	public static String getProxyId() {
		return RedisBungee.getApi().getServerId();
	}

	public static void sendRedisMessage(Player p, NegativityMessage message) {
		try {
			RedisBungee.getApi().sendChannelMessage(REDIS_CHANNEL,
					new String(NegativityMessagesManager.writeMessage(new RedisNegativityMessage(p.getUniqueId(), BungeeNegativity.getProxyId(), message))));
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	public static Player tryGetPlayer(String name) {
		return tryGetPlayer(RedisBungee.getApi().getUuidFromName(name));
	}

	public static Player tryGetPlayer(UUID uuid) {
		if (uuid == null || !RedisBungee.getApi().isPlayerOnline(uuid)) // player not online
			return null;
		return NegativityPlayer.getNegativityPlayer(uuid, () -> new RedisBungeePlayer(uuid)).getPlayer();
	}

	public static String getPlayerName(UUID uuid) {
		return RedisBungee.getApi().getNameFromUuid(uuid);
	}

	public static String getServerNameForPlayer(UUID uuid) {
		return BungeeNegativity.getServerName(RedisBungee.getApi().getServerFor(uuid));
	}

	@EventHandler
	public void pubSub(PubSubMessageEvent e) {
		if (!e.getChannel().equals(REDIS_CHANNEL))
			return;
		try {
			NegativityMessage negMsg = NegativityMessagesManager.readMessage(e.getMessage().getBytes());
			if (negMsg instanceof RedisNegativityMessage) {
				RedisNegativityMessage redisMsg = (RedisNegativityMessage) negMsg;
				UUID uuid = redisMsg.getUUID();
				if (ProxyServer.getInstance().getPlayer(uuid) != null) {
					Adapter.getAdapter().debug(Debug.GENERAL, "Received redis from " + redisMsg.getProxyId() + " (" + redisMsg.getUUID().toString() + "), sending alert...");
					Player p = NegativityPlayer.getNegativityPlayer(uuid, () -> new BungeePlayer(ProxyServer.getInstance().getPlayer(uuid))).getPlayer();
					EventManager.callEvent(new ProxyChannelNegativityMessageEvent(p, redisMsg.getMessage()));
				}
			} else
				Adapter.getAdapter().getLogger().error("Received message with redis is not supported: " + negMsg.getClass().getSimpleName());
		} catch (Exception exc) {
			exc.printStackTrace();
		}
	}

	@Override
	public boolean isMultiProxy() {
		return true;
	}

	@Override
	public void sendMessage(Player p, NegativityMessage message) {
		sendRedisMessage(p, message);
	}
}
