package com.sourcevolt.anticheatvolt.common.integration.geysermc.floodgate;

import java.util.UUID;

import org.geysermc.floodgate.api.FloodgateApi;

import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.PluginDependentExtension;
import com.sourcevolt.anticheatvolt.universal.bedrock.checker.BedrockPlayerChecker;
import com.sourcevolt.anticheatvolt.universal.bedrock.checker.BedrockPlayerCheckerProvider;

public class FloodGateBedrockPlayerChecker implements BedrockPlayerChecker {
	
	@Override
	public boolean isBedrockPlayer(UUID uuid) {
		return FloodgateApi.getInstance().isFloodgatePlayer(uuid);
	}
	
	public static class Provider implements BedrockPlayerCheckerProvider, PluginDependentExtension {
		
		@Override
		public BedrockPlayerChecker create(Adapter adapter) {
			return new FloodGateBedrockPlayerChecker();
		}
		
		@Override
		public String getPluginId() {
			return "floodgate";
		}
	}
}
