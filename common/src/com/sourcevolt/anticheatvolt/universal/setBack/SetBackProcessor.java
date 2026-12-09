package com.sourcevolt.anticheatvolt.universal.setBack;

import com.sourcevolt.anticheatvolt.api.entity.Player;

public interface SetBackProcessor {

	/**
	 * Get the name of the setback processor.
	 * 
	 * @return processor name
	 */
	String getName();
	
	/**
	 * Perform set back to player.
	 * Don't check if the player can receive it, just do it.
	 * 
	 * @param p the player which will have to be setted back
	 */
	void perform(Player p);
}
