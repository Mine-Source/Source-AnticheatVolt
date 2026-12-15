package com.sourcevolt.anticheatvolt.common.protocols.data;

import java.util.ArrayList;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class TimerData extends CheckData {
	
	public List<Integer> timerCount = new ArrayList<>();
	
	public TimerData(VoltPlayer np) {
		super(np);
	}
}
