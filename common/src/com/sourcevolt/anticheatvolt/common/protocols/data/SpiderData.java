package com.sourcevolt.anticheatvolt.common.protocols.data;

import java.util.ArrayList;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class SpiderData extends CheckData {

	public List<Double> lastY = new ArrayList<>();
	public Location lastSpiderLoc = null;
	public double lastDistance = 0;
	public int spiderSameDist = 0;
	
	public SpiderData(VoltPlayer np) {
		super(np);
	}
}
