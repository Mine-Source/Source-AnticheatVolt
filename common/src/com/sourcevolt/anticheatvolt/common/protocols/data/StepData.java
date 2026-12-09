package com.sourcevolt.anticheatvolt.common.protocols.data;

import java.util.ArrayList;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class StepData extends CheckData {
	
	public List<Double> oldY = new ArrayList<>();
	
	public StepData(NegativityPlayer np) {
		super(np);
	}
}
