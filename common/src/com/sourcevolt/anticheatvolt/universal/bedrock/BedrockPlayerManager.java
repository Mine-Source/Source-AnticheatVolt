package com.sourcevolt.anticheatvolt.universal.bedrock;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.packets.BedrockClientData;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.bedrock.checker.BedrockPlayerChecker;
import com.sourcevolt.anticheatvolt.universal.bedrock.checker.BedrockPlayerCheckerProvider;
import com.sourcevolt.anticheatvolt.universal.bedrock.data.BedrockClientDataGetter;
import com.sourcevolt.anticheatvolt.universal.bedrock.data.BedrockClientDataProvider;

public class BedrockPlayerManager {
	
	private static final List<BedrockPlayerChecker> CHECKERS = new ArrayList<>();
	private static final List<BedrockClientDataGetter> DATA_GETTERS = new ArrayList<>();
	
	public static void init() {
		CHECKERS.clear();
		SourceAnticheatVolt.loadExtensions(BedrockPlayerCheckerProvider.class, provider -> {
			BedrockPlayerChecker checker = provider.create(Adapter.getAdapter());
			if (checker != null) {
				CHECKERS.add(checker);
				return true;
			}
			return false;
		});
		DATA_GETTERS.clear();
		SourceAnticheatVolt.loadExtensions(BedrockClientDataProvider.class, provider -> {
			BedrockClientDataGetter checker = provider.create(Adapter.getAdapter());
			if (checker != null) {
				DATA_GETTERS.add(checker);
				return true;
			}
			return false;
		});
	}
	
	public static boolean isBedrockPlayer(UUID uuid) {
		for (BedrockPlayerChecker checker : CHECKERS) {
			if (checker.isBedrockPlayer(uuid)) {
				return true;
			}
		}
		return false;
	}
	
	/**
	 * Get bedrock client data if there is. Else, return null.
	 * 
	 * @param uuid the player UUID
	 * @return the client data, or null if offline/not bedrock
	 */
	public static @Nullable BedrockClientData getBedrockClientData(UUID uuid) {
		for (BedrockClientDataGetter getter : DATA_GETTERS) {
			BedrockClientData data = getter.getClientData(uuid);
			if(data != null)
				return data;
		}
		return null;
	}
}
