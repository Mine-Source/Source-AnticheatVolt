package com.sourcevolt.anticheatvolt.common.protocols.data;

import java.util.ArrayList;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class NukerData extends CheckData {

	public int oldTicks = 0;
	public List<Integer> ticks = new ArrayList<>();
	
	public NukerData(VoltPlayer np) {
		super(np);
	}
}
