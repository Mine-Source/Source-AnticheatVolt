package com.sourcevolt.anticheatvolt.api.events.sourceanticheatvolt;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.CancellableEvent;
import com.sourcevolt.anticheatvolt.api.events.PlayerEvent;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;

public class PlayerCheatBypassEvent extends PlayerEvent implements CancellableEvent {

	private final Cheat c;
	private final int relia;
	private boolean cancel = false;
	
	public PlayerCheatBypassEvent(Player p, Cheat c, int reliability) {
		super(p);
		this.c = c;
		this.relia = reliability;
	}
	
	public Cheat getCheat() {
		return c;
	}
	
	public int getReliability() {
		return relia;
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
