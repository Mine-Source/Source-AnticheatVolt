package com.sourcevolt.anticheatvolt.universal.bedrock.checker;

import com.sourcevolt.anticheatvolt.universal.Adapter;

public interface BedrockPlayerCheckerProvider {
	
	BedrockPlayerChecker create(Adapter adapter);
}
