package com.sourcevolt.anticheatvolt.api.events.player;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.PlayerEvent;
import com.sourcevolt.anticheatvolt.api.location.Location;

public class PlayerTeleportEvent extends PlayerEvent {

	private final Location from, to;
	
	public PlayerTeleportEvent(Player p, Location from, Location to) {
		super(p);
		this.from = from;
		this.to = to;
	}
	
	public Location getFrom() {
		return from;
	}
	
	public Location getTo() {
		return to;
	}
}
