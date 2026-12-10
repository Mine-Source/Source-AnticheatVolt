package com.sourcevolt.anticheatvolt.api.events.channel;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.NegativityMessage;

public class GameChannelNegativityMessageEvent extends ChannelNegativityMessageEvent {

	public GameChannelNegativityMessageEvent(Player p, byte[] data) {
		super(p, data);
	}

    public GameChannelNegativityMessageEvent(Player p, NegativityMessage message) {
        super(p, message);
    }


}
