package com.sourcevolt.anticheatvolt.common.protocols.data;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerChatEvent;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class ChatData extends CheckData {

	public PlayerChatEvent lastChatEvent;
	public int amountSameMessage = 0;
	public long timeLastMessage = 0;
	
	public ChatData(NegativityPlayer np) {
		super(np);
	}
}
