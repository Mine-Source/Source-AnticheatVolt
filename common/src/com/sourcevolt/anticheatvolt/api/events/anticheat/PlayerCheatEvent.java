package com.sourcevolt.anticheatvolt.api.events.sourceanticheatvolt;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.PlayerEvent;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;

public class PlayerCheatEvent extends PlayerEvent {

	private final Cheat c;
	private final int relia;
	
	public PlayerCheatEvent(Player p, Cheat c, int relia) {
		super(p);
		this.c = c;
		this.relia = relia;
	}

	public Cheat getCheat() {
		return c;
	}

	public int getReliability() {
		return relia;
	}
}
