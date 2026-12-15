package com.sourcevolt.anticheatvolt.common.protocols.data;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class UnexpectedPacketData extends CheckData {

	public long vehicleLeft = 0;
	public int lastSlot = -1, timeSlot = 0;
	public boolean waitGround = false;
	
	public UnexpectedPacketData(VoltPlayer np) {
		super(np);
	}
}
