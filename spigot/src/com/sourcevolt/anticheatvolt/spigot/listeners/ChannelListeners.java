package com.sourcevolt.anticheatvolt.spigot.listeners;

import java.util.Arrays;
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
import com.sourcevolt.anticheatvolt.universal.pluginMessages.NegativityMessagesManager;

public class ChannelListeners implements PluginMessageListener {

	@Override
	public void onPluginMessageReceived(String channel, Player p, byte[] data) {
		if (channel.equalsIgnoreCase(SpigotNegativity.CHANNEL_NAME_FML)) {
			if (data.length > 0 && data[0] == 2) {
				try {
					NegativityPlayer.getCached(p.getUniqueId()).mods.putAll(getModData(data));
				} catch (IllegalArgumentException malformedPacket) {
					Adapter.getAdapter().debug(Debug.BEHAVIOR, "Ignored malformed Forge mod-list message.");
				}
			}
			return;
		}

		if (channel.equalsIgnoreCase(NegativityMessagesManager.CHANNEL_ID)) {
			Adapter.getAdapter().debug(Debug.GENERAL, "Receiving channel message");
			EventManager.callEvent(new GameChannelNegativityMessageEvent(SpigotEntityManager.getPlayer(p), data));
		}
	}

	private HashMap<String, String> getModData(byte[] data) {
		HashMap<String, String> mods = new HashMap<>();
		boolean store = false;
		String tempName = null;
		for (int i = 2; i < data.length; store = !store) {
			int end = i + Byte.toUnsignedInt(data[i]) + 1;
			if (end > data.length) {
				throw new IllegalArgumentException("Incomplete Forge mod-list entry");
			}
			byte[] range = Arrays.copyOfRange(data, i + 1, end);
			String string = new String(range);
			if (store)
				mods.put(tempName, string);
			else
				tempName = string;
			i = end;
		}
		return mods;
	}
}
