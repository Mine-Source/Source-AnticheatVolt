package com.sourcevolt.anticheatvolt.spigot.integration.worldguard.v7;

import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.PluginDependentExtension;
import com.sourcevolt.anticheatvolt.universal.playerModifications.PlayerModifications;
import com.sourcevolt.anticheatvolt.universal.playerModifications.PlayerModificationsProvider;

public class WorldGuardPlayerModifications implements PlayerModifications {
	
	@Override
	public boolean isProtected(Player player, Entity damager) {
		return WorldGuardV7Support.isInRegionProtected(player);
	}
	
	public static class Provider implements PlayerModificationsProvider, PluginDependentExtension {
		
		@Override
		public PlayerModifications create(Adapter adapter) {
			return new WorldGuardPlayerModifications();
		}
		
		@Override
		public String getPluginId() {
			return "WorldGuard";
		}
	}
}
