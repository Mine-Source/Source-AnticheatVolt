package com.sourcevolt.anticheatvolt.universal.multiVersion;

import java.util.ArrayList;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.Version;

public class PlayerVersionManager {
	
	private static final List<PlayerVersionFetcher> FETCHERS = new ArrayList<>();
	
	public static void init() {
		FETCHERS.clear();
		Adapter adapter = Adapter.getAdapter();
		SourceAnticheatVolt.loadExtensions(PlayerVersionFetcherProvider.class, provider -> {
			PlayerVersionFetcher fetcher = provider.create(adapter);
			if (fetcher != null) {
				FETCHERS.add(fetcher);
				return true;
			}
			return false;
		});
	}
	
	public static Version getPlayerVersion(Player player) {
		for (PlayerVersionFetcher fetcher : FETCHERS) {
			Version playerVersion = fetcher.getPlayerVersion(player);
			if (playerVersion != null) {
				return playerVersion;
			}
		}
		return Adapter.getAdapter().getServerVersion(); // prefer use server version that HIGHEST, because it seems to be the srv version without ViaVersion of something
	}
	
	public static int getPlayerProtocolVersion(Player player) {
		for (PlayerVersionFetcher fetcher : FETCHERS) {
			Integer playerVersion = fetcher.getPlayerProtocolVersion(player);
			if (playerVersion != null) {
				return playerVersion;
			}
		}
		return Version.getVersion().getFirstProtocolNumber();
	}
}
