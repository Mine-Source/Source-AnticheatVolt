package com.sourcevolt.anticheatvolt.common.protocols.data;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class NoFallData extends CheckData {

	public float lastFloat = 0;
	public boolean useAntiNofall = false;
	
	public NoFallData(NegativityPlayer np) {
		super(np);
	}
}
