package com.sourcevolt.anticheatvolt.api.protocols;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;

public abstract class CheckData {

	protected NegativityPlayer np;
	
	public CheckData(NegativityPlayer np) {
		this.np = np;
	}
	
	public NegativityPlayer getNegativityPlayer() {
		return np;
	}
}
