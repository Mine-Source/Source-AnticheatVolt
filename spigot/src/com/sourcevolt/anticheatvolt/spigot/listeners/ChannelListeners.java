package com.sourcevolt.anticheatvolt.spigot.listeners;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;

import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.events.EventManager;
import com.sourcevolt.anticheatvolt.api.events.channel.GameChannelNegativityMessageEvent;
import com.sourcevolt.anticheatvolt.spigot.SpigotNegativity;
import com.sourcevolt.anticheatvolt.spigot.impl.entity.SpigotEntityManager;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.logger.Debug;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.NegativityMessage;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.NegativityMessagesManager;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.PluginMessageSecurity;

public class ChannelListeners implements PluginMessageListener {

	private static final int MAX_PLUGIN_MESSAGE_BYTES = PluginMessageSecurity.MAX_ENVELOPE_LENGTH;
	private static final int MAX_MOD_ENTRIES = 512;
	private static final int MAX_MOD_FIELD_BYTES = 256;

	@Override
	public void onPluginMessageReceived(String channel, Player p, byte[] data) {
		if (channel == null || p == null || data == null || data.length > MAX_PLUGIN_MESSAGE_BYTES) {
			return;
		}
		if (channel.equalsIgnoreCase(SpigotNegativity.CHANNEL_NAME_FML)) {
			if (data.length > 0 && data[0] == 2) {
				NegativityPlayer cached = NegativityPlayer.getCached(p.getUniqueId());
				if (cached == null) {
					Adapter.getAdapter().debug(Debug.BEHAVIOR, "Ignored Forge mod-list message before player state initialization.");
					return;
				}
				try {
					cached.mods.putAll(getModData(data));
				} catch (IllegalArgumentException malformedPacket) {
					Adapter.getAdapter().debug(Debug.BEHAVIOR, "Ignored malformed Forge mod-list message.");
				}
			}
			return;
		}

		if (channel.equalsIgnoreCase(NegativityMessagesManager.CHANNEL_ID)) {
			String secret = Adapter.getAdapter().getConfig().getString("plugin-messaging.secret", "");
			byte[] verifiedPayload = PluginMessageSecurity.verify(data, secret);
			if (verifiedPayload == null) {
				Adapter.getAdapter().debug(Debug.BEHAVIOR, "Rejected unauthenticated or replayed proxy plugin message.");
				return;
			}
            NegativityMessage message;
            try {
                message = NegativityMessagesManager.readMessage(verifiedPayload);
            } catch (IOException | RuntimeException malformedMessage) {
                Adapter.getAdapter().debug(Debug.BEHAVIOR, "Rejected malformed authenticated proxy plugin message.");
                return;
            }
            if (message == null) {
                Adapter.getAdapter().debug(Debug.BEHAVIOR, "Rejected authenticated proxy plugin message with an unknown message ID.");
                return;
            }
            EventManager.callEvent(new GameChannelNegativityMessageEvent(SpigotEntityManager.getPlayer(p), message));
		}
	}

	private HashMap<String, String> getModData(byte[] data) {
		if (data.length < 2 || data[0] != 2) {
			throw new IllegalArgumentException("Invalid Forge mod-list header");
		}
		HashMap<String, String> mods = new HashMap<>();
		boolean readingVersion = false;
		String modName = null;
		int entries = 0;
		for (int index = 2; index < data.length;) {
			int fieldLength = Byte.toUnsignedInt(data[index]);
			int start = index + 1;
			int end = start + fieldLength;
			if ((!readingVersion && fieldLength == 0) || fieldLength > MAX_MOD_FIELD_BYTES || end > data.length) {
				throw new IllegalArgumentException("Invalid Forge mod-list field length");
			}
			String field = new String(data, start, fieldLength, StandardCharsets.UTF_8);
			if (!readingVersion && field.isBlank()) {
				throw new IllegalArgumentException("Empty Forge mod identifier");
			}
			if (readingVersion) {
				mods.put(modName, field);
				entries++;
				if (entries > MAX_MOD_ENTRIES) {
					throw new IllegalArgumentException("Forge mod-list entry limit exceeded");
				}
				modName = null;
			} else {
				modName = field;
			}
			readingVersion = !readingVersion;
			index = end;
		}
		if (readingVersion) {
			throw new IllegalArgumentException("Forge mod-list is missing a version field");
		}
		return mods;
	}
}
