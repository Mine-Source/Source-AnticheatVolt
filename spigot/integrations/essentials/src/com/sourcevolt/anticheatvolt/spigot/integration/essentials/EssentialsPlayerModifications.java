package com.sourcevolt.anticheatvolt.spigot.integration.essentials;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.PluginDependentExtension;
import com.sourcevolt.anticheatvolt.universal.playerModifications.PlayerModifications;
import com.sourcevolt.anticheatvolt.universal.playerModifications.PlayerModificationsProvider;

public class EssentialsPlayerModifications implements PlayerModifications {

	@Override
	public boolean canFly(Player player) {
		return player.hasPermission("essentials.fly");
	}
	
	@Override
	public boolean isSpeedUnlocked(Player player) {
		return player.hasPermission("essentials.speed");
	}
	
    public static class Provider implements PlayerModificationsProvider, PluginDependentExtension {
	
		@Override
		public PlayerModifications create(Adapter adapter) {
			return new EssentialsPlayerModifications();
		}
	
		@Override
		public String getPluginId() {
			return "Essentials";
		}
	}
}
