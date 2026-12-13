package com.sourcevolt.anticheatvolt.universal;

import java.io.IOException;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventManager;
import com.sourcevolt.anticheatvolt.api.events.plugins.ProxyPluginListEvent;
import com.sourcevolt.anticheatvolt.universal.logger.Debug;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.VoltMessagesManager;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.ProxyPingMessage;

public class ProxyCompanionManager {

	private static boolean foundCompanion = false, protocolVersionMismatch = false, forceCompagnion = false;
	public static boolean searchedCompanion = false;

	public static boolean isIntegrationEnabled() {
		return forceCompagnion || (foundCompanion && !protocolVersionMismatch && !Adapter.getAdapter().getConfig().getBoolean("disableProxyIntegration"));
	}

	public static void foundCompanion(ProxyPingMessage message) {
		foundCompanion = true;
		
		int protocolVersion = message.getProtocol();
		int ourProtocolVersion = VoltMessagesManager.PROTOCOL_VERSION;
		Adapter ada = Adapter.getAdapter();
		if (ada.getConfig().getBoolean("disableProxyIntegration", false)) {
			ada.getLogger().info("Proxy companion plugin found, but is forcibly disabled.");
		} else if (protocolVersion != ourProtocolVersion) {
			protocolVersionMismatch = true;
			ada.getLogger().warn("Proxy companion plugin found BUT :");
			ada.getLogger().warn("Protocol version (" + protocolVersion + ") is not the same a ours (" + ourProtocolVersion + ") so it won't be used.");
			ada.getLogger().warn("Please upgrade your version of SourceAnticheatVolt on proxy !");
		} else {
			ada.getLogger().info("Proxy companion plugin found, it will be used. " + message.getPlugins().size() + " plugins founded on proxy.");
			EventManager.callEvent(new ProxyPluginListEvent(message.getPlugins()));
		}
	}
	
	public static void forceCompanion() {
		forceCompagnion = true;
		searchedCompanion = true;
	}
	
	public static void sendProxyPingIfShould(Player p) {
		if(!searchedCompanion)
			sendProxyPing(p);
	}
	
	public static void sendProxyPing(Player p) {
		searchedCompanion = true;
		try {
			Adapter.getAdapter().debug(Debug.GENERAL, "Sending ping message...");
			byte[] pingMessage = VoltMessagesManager.writeMessage(new ProxyPingMessage(VoltMessagesManager.PROTOCOL_VERSION));
			// Platform player adapters authenticate the channel envelope centrally.
			p.sendPluginMessage(VoltMessagesManager.CHANNEL_ID, pingMessage);
		} catch (IOException exc) {
			Adapter.getAdapter().getLogger().warn("Could not encode proxy companion ping: " + exc.getMessage());
		}
	}}
