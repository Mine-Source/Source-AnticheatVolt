package com.sourcevolt.anticheatvolt.common.protocols.data;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class SneakData extends CheckData {

	public boolean wasSneaking = false, lastSecond = false;
	public double buffer = 0;
	
	public SneakData(VoltPlayer np) {
		super(np);
	}
}
