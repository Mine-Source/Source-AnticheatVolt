package com.sourcevolt.anticheatvolt.api.events.others;

import com.sourcevolt.anticheatvolt.api.commands.CommandSender;
import com.sourcevolt.anticheatvolt.api.events.Event;

public class CommandExecutionEvent implements Event {

	private final CommandSender sender;
	private final String[] arg;
	private final String command, prefix;
	private boolean hasGoodResult = true, managedByNegativity = false;

	public CommandExecutionEvent(String command, CommandSender sender, String[] arg, String prefix) {
		this.command = command;
		this.sender = sender;
		this.arg = arg;
		this.prefix = prefix;
	}

	public String getCommand() {
		return command;
	}

	public CommandSender getSender() {
		return sender;
	}

	public String[] getArgument() {
		return arg;
	}

	public String getPrefix() {
		return prefix;
	}

	public boolean hasGoodResult() {
		return hasGoodResult;
	}
	
	public void setGoodResult(boolean hasGoodResult) {
		this.hasGoodResult = hasGoodResult;
	}
	
	public boolean isManagedByNegativity() {
		return managedByNegativity;
	}
	
	public void setManagedByNegativity(boolean managedByNegativity) {
		this.managedByNegativity = managedByNegativity;
	}
}
