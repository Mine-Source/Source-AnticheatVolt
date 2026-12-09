package com.sourcevolt.anticheatvolt.universal.bypass;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;

public interface BypassChecker {

	/**
	 * Checker if the player has bypass
	 * 
	 * @param p the player which we are looking for bypass
	 * @param c the cheat that we are checking
	 * @return true if the player have bypass
	 */
	boolean hasBypass(Player p, Cheat c);
}
