package com.sourcevolt.anticheatvolt.common.protocols.data;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class RegenData extends CheckData {

	public long lastRegen = 0;
	
	public RegenData(VoltPlayer np) {
		super(np);
	}
}
