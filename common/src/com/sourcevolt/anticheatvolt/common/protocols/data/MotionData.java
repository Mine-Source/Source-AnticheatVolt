package com.sourcevolt.anticheatvolt.common.protocols.data;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class MotionData extends CheckData {

	public int buffer = 0;
	
	public MotionData(VoltPlayer np) {
		super(np);
	}
}
