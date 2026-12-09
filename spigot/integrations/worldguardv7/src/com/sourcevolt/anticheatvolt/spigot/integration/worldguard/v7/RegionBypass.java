package com.sourcevolt.anticheatvolt.spigot.integration.worldguard.v7;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.yaml.Configuration;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.bypass.BypassChecker;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;

public class RegionBypass implements BypassChecker {

	@Override
	public boolean hasBypass(Player p, Cheat c) {
		return WorldGuardV7Support.isInAreas(p.getLocation(), getRegions());
	}
	
	private final Set<CheatKeys> cheats = new HashSet<>();
	private final List<String> regions;
	
	public RegionBypass(Configuration section) {
		for(String possibleCheats : section.getStringList("cheats")) {
			if(possibleCheats.equalsIgnoreCase("all")) {
				cheats.addAll(Cheat.getCheatKeys());
			} else {
				Cheat cheat = Cheat.fromString(possibleCheats);
				if(cheat == null)
					Adapter.getAdapter().getLogger().info("Cannot find the cheat " + possibleCheats + " in region bypass");
				else
					cheats.add(cheat.getKey());
			}
		}
		
		regions = section.getStringList("regions");
	}
	
	public List<String> getRegions() {
		return regions;
	}
}
