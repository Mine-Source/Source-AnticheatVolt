package com.sourcevolt.anticheatvolt.common.protocols.data;

import java.util.ArrayList;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class FastPlaceData extends CheckData {
	
	public List<Integer> times = new ArrayList<>();
	public int lastTick;
	
	public FastPlaceData(NegativityPlayer np) {
		super(np);
	}
}
