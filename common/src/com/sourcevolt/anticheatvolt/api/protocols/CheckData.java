package com.sourcevolt.anticheatvolt.api.protocols;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;

public abstract class CheckData {

	protected VoltPlayer np;
	
	public CheckData(VoltPlayer np) {
		this.np = np;
	}
	
	public VoltPlayer getVoltPlayer() {
		return np;
	}
}
