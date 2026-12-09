package com.sourcevolt.anticheatvolt.universal.bedrock.data;

import java.util.UUID;

import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.api.packets.BedrockClientData;

public interface BedrockClientDataGetter {

	@Nullable BedrockClientData getClientData(UUID uuid);
}
