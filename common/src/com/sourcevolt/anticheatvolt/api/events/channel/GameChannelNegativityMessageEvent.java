package com.sourcevolt.anticheatvolt.api.events.channel;

import com.sourcevolt.anticheatvolt.api.entity.Player;

public class GameChannelNegativityMessageEvent extends ChannelNegativityMessageEvent {

	public GameChannelNegativityMessageEvent(Player p, byte[] data) {
		super(p, data);
	}


}
