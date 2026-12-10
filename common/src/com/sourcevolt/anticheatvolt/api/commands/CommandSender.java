package com.sourcevolt.anticheatvolt.api.commands;

import com.sourcevolt.anticheatvolt.api.VoltObject;

public interface CommandSender extends VoltObject {
	
	void sendMessage(String msg);

	String getName();
}
