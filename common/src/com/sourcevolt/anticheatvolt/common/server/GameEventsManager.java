package com.sourcevolt.anticheatvolt.common.server;

import java.io.ByteArrayOutputStream;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.block.Block;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.EventPriority;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.channel.GameChannelNegativityMessageEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerChangeWorldEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerConnectEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerMoveEvent;
import com.sourcevolt.anticheatvolt.api.events.plugins.ProxyPluginListEvent;
import com.sourcevolt.anticheatvolt.api.impl.server.CompensatedWorld;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.packets.packet.playout.NPacketPlayOutCustomPayload;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.ProxyCompanionManager;
import com.sourcevolt.anticheatvolt.universal.Scheduler;
import com.sourcevolt.anticheatvolt.universal.logger.Debug;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.ClientModsListMessage;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.NegativityMessage;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.NegativityMessagesManager;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.PlayerVersionMessage;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.ProxyPingMessage;

public class GameEventsManager implements Listeners {

	@EventListener
	public void onProxyPlugin(ProxyPluginListEvent e) {
		Adapter.getAdapter().getOnlinePlayers().forEach(this::sendVersionRequest);
	}

	@EventListener
	public void onJoin(PlayerConnectEvent e) {
		Player p = e.getPlayer();
		if (ProxyCompanionManager.isIntegrationEnabled()) {
			sendVersionRequest(p);
		} else if (!ProxyCompanionManager.searchedCompanion) {
			Scheduler.getInstance().runDelayed(() -> ProxyCompanionManager.sendProxyPing(p), 20);
		}
	}

	private void sendVersionRequest(Player p) {
		try {
			ByteArrayOutputStream stream = new ByteArrayOutputStream();
			stream.write(NegativityMessagesManager.CHANNEL_ID.getBytes("UTF8"));
			stream.write(0);
			p.sendPacket(new NPacketPlayOutCustomPayload("REGISTER", stream.toByteArray()));
			p.sendPacket(new NPacketPlayOutCustomPayload(NegativityMessagesManager.CHANNEL_ID, NegativityMessagesManager.writeMessage(new PlayerVersionMessage(p.getUniqueId(), null))));
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	@EventListener
	public void onChannelMessage(GameChannelNegativityMessageEvent e) {
		Player p = e.getPlayer();
		NegativityMessage message = e.getMessage();
		Adapter.getAdapter().debug(Debug.GENERAL, "Message: " + (message == null ? null : message.messageId() + ": " + message.getClass().getSimpleName()));
		if (message instanceof ProxyPingMessage) {
			ProxyPingMessage pingMessage = (ProxyPingMessage) message;
			ProxyCompanionManager.foundCompanion(pingMessage);
		} else if (message instanceof ClientModsListMessage) {
			ClientModsListMessage modsMessage = (ClientModsListMessage) message;
			NegativityPlayer np = NegativityPlayer.getNegativityPlayer(p);
			if (!modsMessage.getMods().isEmpty()) {
				np.mods.clear();
				np.mods.putAll(modsMessage.getMods());
			}
		} else if (message instanceof PlayerVersionMessage) {
			p.setPlayerVersion(((PlayerVersionMessage) message).getVersion());
		} else if (message != null) {
			Adapter.getAdapter().getLogger().warn("Received unexpected plugin message " + message.getClass().getName());
		}
	}

	@EventListener(priority = EventPriority.POST)
	public void onMove(PlayerMoveEvent e) {
		if (!e.isMovePosition() || e.isCancelled())
			return;
		Player p = e.getPlayer();
		NegativityPlayer np = NegativityPlayer.getNegativityPlayer(p);
		Block below = p.getLocation().clone().sub(0, 1, 0).getBlock();
		if (below.getType().equals(Materials.SLIME_BLOCK)) {
			np.isUsingSlimeBlock = true;
		} else if (np.isUsingSlimeBlock && (p.isOnGround() && !below.getType().equals(Materials.AIR)))
			np.isUsingSlimeBlock = false;
	}

	@EventListener
	public void changeWorld(PlayerChangeWorldEvent e) {
		Player p = e.getPlayer();
		p.setInternalWorld(new CompensatedWorld(p, e.getServerWorld()));
	}
}
