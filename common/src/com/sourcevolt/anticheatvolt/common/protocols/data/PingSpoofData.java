package com.sourcevolt.anticheatvolt.common.protocols.data;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class PingSpoofData extends CheckData {

	public long pingId = 0, pingTime = 0;
	
	public PingSpoofData(VoltPlayer np) {
		super(np);
	}
}
