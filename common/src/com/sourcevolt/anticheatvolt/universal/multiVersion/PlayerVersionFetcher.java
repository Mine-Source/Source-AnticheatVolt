package com.sourcevolt.anticheatvolt.universal.multiVersion;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.universal.Version;

public interface PlayerVersionFetcher {

	Version getPlayerVersion(Player player);
	Integer getPlayerProtocolVersion(Player player);
}
