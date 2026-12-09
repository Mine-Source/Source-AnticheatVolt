package com.sourcevolt.anticheatvolt.api.events.player;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.PlayerEvent;
import com.sourcevolt.anticheatvolt.api.location.World;

public class PlayerChangeWorldEvent extends PlayerEvent {

	private World serverWorld;
	
	public PlayerChangeWorldEvent(Player p, World next) {
		super(p);
		this.serverWorld = next;
	}
	
	/**
	 * Get next world server
	 * 
	 * @return next world
	 */
	public World getServerWorld() {
		return serverWorld;
	}
}
