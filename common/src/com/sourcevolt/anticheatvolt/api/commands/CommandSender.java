package com.sourcevolt.anticheatvolt.api.commands;

import com.sourcevolt.anticheatvolt.api.NegativityObject;

public interface CommandSender extends NegativityObject {
	
	void sendMessage(String msg);

	String getName();
}
