package com.sourcevolt.anticheatvolt.api.events.player;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.PlayerEvent;

public class PlayerDeathEvent extends PlayerEvent {

	public PlayerDeathEvent(Player p) {
		super(p);
	}
	
}
