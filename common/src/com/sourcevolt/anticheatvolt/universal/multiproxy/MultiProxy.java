package com.sourcevolt.anticheatvolt.universal.multiproxy;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.NegativityMessage;

public interface MultiProxy {

	/**
	 * Know if the proxy sender is using multiproxy
	 * 
	 * @return true if using multiproxy
	 */
	boolean isMultiProxy();
	
	void sendMessage(Player p, NegativityMessage message);
}
