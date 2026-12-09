package com.sourcevolt.anticheatvolt.api.events.channel;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.NegativityMessage;

public class ProxyChannelNegativityMessageEvent extends ChannelNegativityMessageEvent {
	
	public ProxyChannelNegativityMessageEvent(Player p, byte[] data) {
		super(p, data);
	}

	public ProxyChannelNegativityMessageEvent(Player p, NegativityMessage message) {
		super(p, message);
	}
}
