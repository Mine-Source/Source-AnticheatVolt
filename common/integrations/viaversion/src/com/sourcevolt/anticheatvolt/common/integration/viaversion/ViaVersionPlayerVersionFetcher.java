package com.sourcevolt.anticheatvolt.common.integration.viaversion;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.PluginDependentExtension;
import com.sourcevolt.anticheatvolt.universal.Version;
import com.sourcevolt.anticheatvolt.universal.multiVersion.PlayerVersionFetcher;
import com.sourcevolt.anticheatvolt.universal.multiVersion.PlayerVersionFetcherProvider;
import com.viaversion.viaversion.api.Via;

public class ViaVersionPlayerVersionFetcher implements PlayerVersionFetcher {

	@Override
	public Version getPlayerVersion(Player p) {
		return Version.getVersionByProtocolID(Via.getAPI().getPlayerVersion(p.getUniqueId()));
	}
	
	@Override
	public Integer getPlayerProtocolVersion(Player p) {
		return Via.getAPI().getPlayerVersion(p.getUniqueId());
	}
	
	public static class Provider implements PlayerVersionFetcherProvider, PluginDependentExtension {
		
		@Override
		public PlayerVersionFetcher create(Adapter adapter) {
			return new ViaVersionPlayerVersionFetcher();
		}
		
		@Override
		public String getPluginId() {
			return "ViaVersion";
		}
	}
}
