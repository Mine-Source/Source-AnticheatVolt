package com.sourcevolt.anticheatvolt.common.protocols.data;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class NoSlowDownData extends CheckData {

	public double eatingDistance = 0;
	public boolean onSoulSand = false;
	
	public NoSlowDownData(VoltPlayer np) {
		super(np);
	}
}
