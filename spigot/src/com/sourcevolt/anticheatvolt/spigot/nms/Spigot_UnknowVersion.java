package com.sourcevolt.anticheatvolt.spigot.nms;

import com.sourcevolt.anticheatvolt.spigot.SpigotNegativity;
import com.sourcevolt.anticheatvolt.spigot.utils.PacketUtils;

public class Spigot_UnknowVersion extends SpigotVersionAdapter {
	
	public Spigot_UnknowVersion(String version) {
		super(PacketUtils.getProtocolVersion());
		SpigotNegativity.getInstance().getLogger().warning("Failed to find version adapter for " + version + ".");
	}

	@Override
	public String getTpsFieldName() {
		return "tickTimesNanos";
	}
}
