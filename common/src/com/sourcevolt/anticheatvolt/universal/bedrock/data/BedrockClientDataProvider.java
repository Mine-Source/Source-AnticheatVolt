package com.sourcevolt.anticheatvolt.universal.bedrock.data;

import com.sourcevolt.anticheatvolt.universal.Adapter;

public interface BedrockClientDataProvider {
	
	BedrockClientDataGetter create(Adapter adapter);
}
