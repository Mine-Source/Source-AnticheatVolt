package com.sourcevolt.anticheatvolt.common.protocols.data;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class GroundSpoofData extends CheckData {

	public boolean wasAlert = false;
	
	public GroundSpoofData(VoltPlayer np) {
		super(np);
	}
}
