package com.sourcevolt.anticheatvolt.universal;

import java.io.IOException;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventManager;
import com.sourcevolt.anticheatvolt.api.events.plugins.ProxyPluginListEvent;
import com.sourcevolt.anticheatvolt.universal.logger.Debug;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.VoltMessagesManager;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.ProxyPingMessage;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.PluginMessageSecurity;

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
			Adapter adapter = Adapter.getAdapter();
			String secret = adapter.getConfig().getString("plugin-messaging.secret", "");
			byte[] pingMessage = VoltMessagesManager.writeMessage(
					new ProxyPingMessage(VoltMessagesManager.PROTOCOL_VERSION));
			byte[] authenticated = PluginMessageSecurity.sign(pingMessage, secret);
			adapter.debug(Debug.GENERAL, "Sending authenticated proxy companion ping...");
			p.sendPluginMessage(VoltMessagesManager.CHANNEL_ID, authenticated);
		} catch (IOException exc) {
			Adapter.getAdapter().getLogger().warn("Could not encode proxy companion ping: " + exc.getMessage());
		} catch (IllegalArgumentException missingSecret) {
			Adapter.getAdapter().getLogger().warn(
					"Proxy companion integration is disabled until plugin-messaging.secret is configured on Paper and Velocity.");
		}
	}
}
