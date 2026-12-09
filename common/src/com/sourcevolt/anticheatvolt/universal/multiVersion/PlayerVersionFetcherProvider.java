package com.sourcevolt.anticheatvolt.universal.multiVersion;

import com.sourcevolt.anticheatvolt.universal.Adapter;

public interface PlayerVersionFetcherProvider {
	
	PlayerVersionFetcher create(Adapter adapter);
}
