package com.sourcevolt.anticheatvolt.universal.bypass.checkers;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.universal.bypass.BypassChecker;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;

public class AliveBypass implements BypassChecker {

	@Override
	public boolean hasBypass(Player p, Cheat c) {
		return p.isDead() || p.getHealth() == 0.0;
	}
}
