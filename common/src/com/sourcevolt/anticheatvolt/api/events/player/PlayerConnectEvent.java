package com.sourcevolt.anticheatvolt.api.events.player;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.PlayerEvent;

public class PlayerConnectEvent extends PlayerEvent {

	private final VoltPlayer np;
	private String joinMessage;
	
	public PlayerConnectEvent(Player p, VoltPlayer np, String joinMessage) {
		super(p);
		this.np = np;
		this.joinMessage = joinMessage;
	}
	
	public VoltPlayer getVoltPlayer() {
		return np;
	}
	
	public String getJoinMessage() {
		return joinMessage;
	}
	
	public void setJoinMessage(String joinMessage) {
		this.joinMessage = joinMessage;
	}
}
