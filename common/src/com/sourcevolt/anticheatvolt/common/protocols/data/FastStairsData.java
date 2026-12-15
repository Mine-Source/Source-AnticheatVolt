package com.sourcevolt.anticheatvolt.common.protocols.data;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class FastStairsData extends CheckData {

	public double distance = 0;
	
	public FastStairsData(VoltPlayer np) {
		super(np);
	}
}
