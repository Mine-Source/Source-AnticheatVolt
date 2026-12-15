package com.sourcevolt.anticheatvolt.api.events.channel;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.VoltMessage;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.VoltMessagesManager;

public class ChannelVoltMessageEvent extends ChannelMessageEvent {

	private VoltMessage message;
	
	public ChannelVoltMessageEvent(Player p, byte[] data) {
		super(p, VoltMessagesManager.CHANNEL_ID, data);
		try {
			this.message = VoltMessagesManager.readMessage(data);
		} catch (Exception e) {
			e.printStackTrace();
		}
	}
	
	public ChannelVoltMessageEvent(Player p, VoltMessage message) {
		super(p, VoltMessagesManager.CHANNEL_ID, toData(message));
		this.message = message;
	}
	
	public VoltMessage getMessage() {
		return message;
	}
	
	private static byte[] toData(VoltMessage message) {
		try {
			return VoltMessagesManager.writeMessage(message);
		} catch (Exception e) {
			e.printStackTrace();
			return new byte[0];
		}
	}
}
