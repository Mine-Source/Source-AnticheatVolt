package com.sourcevolt.anticheatvolt.api.events.channel;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.VoltMessage;

public class ProxyChannelVoltMessageEvent extends ChannelVoltMessageEvent {
	
	public ProxyChannelVoltMessageEvent(Player p, byte[] data) {
		super(p, data);
	}

	public ProxyChannelVoltMessageEvent(Player p, VoltMessage message) {
		super(p, message);
	}
}
