package com.sourcevolt.anticheatvolt.api.events.channel;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.VoltMessage;

public class GameChannelVoltMessageEvent extends ChannelVoltMessageEvent {

	public GameChannelVoltMessageEvent(Player p, byte[] data) {
		super(p, data);
	}

    public GameChannelVoltMessageEvent(Player p, VoltMessage message) {
        super(p, message);
    }


}
