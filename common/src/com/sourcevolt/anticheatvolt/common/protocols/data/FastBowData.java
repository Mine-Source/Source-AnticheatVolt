package com.sourcevolt.anticheatvolt.common.protocols.data;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class FastBowData extends CheckData {

	public long lastShot = 0;
	
	public FastBowData(NegativityPlayer np) {
		super(np);
	}

}
