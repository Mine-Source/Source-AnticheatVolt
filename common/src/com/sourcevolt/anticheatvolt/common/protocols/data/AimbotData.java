package com.sourcevolt.anticheatvolt.common.protocols.data;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class AimbotData extends CheckData {

	public List<Double> allPitchs = new ArrayList<Double>(Arrays.asList(0d, 0d, 0d, 0d, 0d, 0d, 0d));
	public List<Integer> allInvalidChanges = new ArrayList<Integer>(Arrays.asList(0, 0, 0, 0, 0, 0, 0));
	public int ratioStreak = 0;
	public double lastDeltaPitchStreak = 0;
	
	public AimbotData(VoltPlayer np) {
		super(np);
	}

	public void resetAttackSamples() {
		allPitchs.clear();
		allInvalidChanges.clear();
		for (int i = 0; i < 7; i++) {
			allPitchs.add(0.0D);
			allInvalidChanges.add(0);
		}
	}
}
