package com.sourcevolt.anticheatvolt.common.protocols.data;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class GroundSpoofData extends CheckData {

	public boolean wasAlert = false;
	
	public GroundSpoofData(NegativityPlayer np) {
		super(np);
	}
}
