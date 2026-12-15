package com.sourcevolt.anticheatvolt.universal.bypass;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.yaml.Configuration;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.bypass.checkers.AliveBypass;
import com.sourcevolt.anticheatvolt.universal.bypass.checkers.ItemUseBypass;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;

public class BypassManager {
	
	private static final List<BypassChecker> BYPASS_CHECKER = new ArrayList<>();

	/**
	 * Load all bypass.
	 * Support reload
	 * 
	 * Warn: it clean all previous Bypass checker.
	 */
	public static void loadBypass() {
		BYPASS_CHECKER.clear();
		
		addBypassChecker(new AliveBypass());
		
		Adapter ada = Adapter.getAdapter();
		Configuration configItems = ada.getConfig().getSection("items");
		if(configItems != null) {
			configItems.getKeys().forEach((key) -> {
				addBypassChecker(new ItemUseBypass(key, configItems.getSection(key)));
			});
		}

		SourceAnticheatVolt.loadExtensions(BypassCheckerProvider.class, provider -> {
			Collection<BypassChecker> checkers = provider.create(ada);
			if (!checkers.isEmpty()) {
				BYPASS_CHECKER.addAll(checkers);
				return true;
			}
			return false;
		});
	}
	
	/**
	 * Add a bypass checker
	 * 
	 * @param bc the bypass checker to add
	 */
	public static void addBypassChecker(BypassChecker bc) {
		BYPASS_CHECKER.add(bc);
	}
	
	/**
	 * Check if the player have at least one bypass.
	 * 
	 * @param p the player which we are looking to bypass
	 * @param c the cheat that we are checking
	 * @return true if the player can bypass
	 */
	public static boolean hasBypass(Player p, Cheat c) {
		for(BypassChecker bc : new ArrayList<>(BYPASS_CHECKER))
			if(bc.hasBypass(p, c))
				return true;
		return false;
	}
}
