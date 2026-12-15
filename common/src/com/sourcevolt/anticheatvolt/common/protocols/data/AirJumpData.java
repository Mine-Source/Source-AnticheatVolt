package com.sourcevolt.anticheatvolt.common.protocols.data;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class AirJumpData extends CheckData {

	public double diffY = 0;
	public boolean goingDown = false;
	
	public AirJumpData(VoltPlayer np) {
		super(np);
	}
}
