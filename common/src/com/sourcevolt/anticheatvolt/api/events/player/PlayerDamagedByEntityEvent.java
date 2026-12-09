package com.sourcevolt.anticheatvolt.api.events.player;

import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.CancellableEvent;
import com.sourcevolt.anticheatvolt.api.events.PlayerEvent;

public class PlayerDamagedByEntityEvent extends PlayerEvent implements CancellableEvent {

	private boolean cancel;
	private final Entity damager;
	
	public PlayerDamagedByEntityEvent(Player cible, Entity damager) {
		super(cible);
		this.damager = damager;
	}

	public Entity getDamager() {
		return damager;
	}

	@Override
	public boolean isCancelled() {
		return cancel;
	}

	@Override
	public void setCancelled(boolean cancel) {
		this.cancel = cancel;
	}
}
