package com.sourcevolt.anticheatvolt.common.protocols.data;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class FastStairsData extends CheckData {

	public double distance = 0;
	
	public FastStairsData(NegativityPlayer np) {
		super(np);
	}
}
