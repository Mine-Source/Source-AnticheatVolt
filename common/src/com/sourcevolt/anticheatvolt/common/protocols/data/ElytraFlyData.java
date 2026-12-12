package com.sourcevolt.anticheatvolt.common.protocols.data;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class ElytraFlyData extends CheckData {

	public boolean useBypass = false;
	
	public ElytraFlyData(VoltPlayer np) {
		super(np);
	}
}
