package com.sourcevolt.anticheatvolt.api.events.channel;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.NegativityMessage;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.NegativityMessagesManager;

public class ChannelNegativityMessageEvent extends ChannelMessageEvent {

	private NegativityMessage message;
	
	public ChannelNegativityMessageEvent(Player p, byte[] data) {
		super(p, NegativityMessagesManager.CHANNEL_ID, data);
		try {
			this.message = NegativityMessagesManager.readMessage(data);
		} catch (Exception e) {
			e.printStackTrace();
		}
	}
	
	public ChannelNegativityMessageEvent(Player p, NegativityMessage message) {
		super(p, NegativityMessagesManager.CHANNEL_ID, toData(message));
		this.message = message;
	}
	
	public NegativityMessage getMessage() {
		return message;
	}
	
	private static byte[] toData(NegativityMessage message) {
		try {
			return NegativityMessagesManager.writeMessage(message);
		} catch (Exception e) {
			e.printStackTrace();
			return new byte[0];
		}
	}
}
