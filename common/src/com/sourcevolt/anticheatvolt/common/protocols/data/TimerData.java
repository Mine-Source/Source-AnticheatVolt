package com.sourcevolt.anticheatvolt.common.protocols.data;

import java.util.ArrayList;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class TimerData extends CheckData {
	
	public List<Integer> timerCount = new ArrayList<>();
	
	public TimerData(NegativityPlayer np) {
		super(np);
	}
}
