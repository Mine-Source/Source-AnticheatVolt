package com.sourcevolt.anticheatvolt.common.protocols.data;

import java.util.ArrayList;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;
import com.sourcevolt.anticheatvolt.common.protocols.data.TinyVerticalDeltaWindow;

public class FlyData extends CheckData {

	public double groundWarn = 0;
	public int notMovingY = 0, nbAirBelow = 0;
	public boolean boatFalling = false, wasOnGround = false;
	public List<Double> flyMove = new ArrayList<>();
	public double lastY = 0;
	public final TinyVerticalDeltaWindow suspiciousYWindow = new TinyVerticalDeltaWindow();
	
	public FlyData(VoltPlayer np) {
		super(np);
	}
}
