package com.sourcevolt.anticheatvolt.api.events.sourceanticheatvolt;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.CancellableEvent;
import com.sourcevolt.anticheatvolt.api.events.PlayerEvent;

public class ShowAlertPermissionEvent extends PlayerEvent implements CancellableEvent {

	private final boolean basicPerm;
	private final VoltPlayer np;
	private boolean cancel = false;
	
	public ShowAlertPermissionEvent(Player p, VoltPlayer np, boolean hasBasicPerm) {
		super(p);
		this.np = np;
		this.basicPerm = hasBasicPerm;
	}
	
	public VoltPlayer getVoltPlayer() {
		return np;
	}
	
	/**
	 * Know if the player has the basic permission to see alert
	 * 
	 * @return true if player have showAlert permission
	 */
	public boolean hasBasicPerm() {
		return basicPerm;
	}
	
	/**
	 * Check if a player has the permission to see alert.
	 * Count if it's cancelled and if the player has the needed permission
	 * 
	 * @return true if can see alert
	 */
	public boolean hasPerm() {
		return !isCancelled() && basicPerm;
	}
	
	@Override
	public boolean isCancelled() {
		return cancel;
	}

	@Override
	public void setCancelled(boolean c) {
		cancel = c;
	}
}
