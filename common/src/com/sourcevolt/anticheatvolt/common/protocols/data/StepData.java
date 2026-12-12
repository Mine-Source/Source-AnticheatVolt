package com.sourcevolt.anticheatvolt.common.protocols.data;

import java.util.ArrayList;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class StepData extends CheckData {
	
	public List<Double> oldY = new ArrayList<>();
	
	public StepData(VoltPlayer np) {
		super(np);
	}
}
