package com.sourcevolt.anticheatvolt.spigot.nms;

import com.sourcevolt.anticheatvolt.spigot.utils.PacketUtils;

public class Spigot_1_21_R1 extends SpigotVersionAdapter {

	public Spigot_1_21_R1() {
		super(PacketUtils.getProtocolVersion());
	}

	@Override
	public String getTpsFieldName() {
		return "tickTimesNanos";
	}
}
