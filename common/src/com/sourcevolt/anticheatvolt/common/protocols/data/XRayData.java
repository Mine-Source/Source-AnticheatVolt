package com.sourcevolt.anticheatvolt.common.protocols.data;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class XRayData extends CheckData {

	public Location miningLoc;
	public int miningOre = 0;
	public long mining = 0;
	
	public XRayData(VoltPlayer np) {
		super(np);
	}
}
