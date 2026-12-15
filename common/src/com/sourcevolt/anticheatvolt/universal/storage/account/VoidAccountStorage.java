package com.sourcevolt.anticheatvolt.universal.storage.account;

import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.universal.account.VoltAccount;

public final class VoidAccountStorage extends VoltAccountStorage {

	public static final VoidAccountStorage INSTANCE = new VoidAccountStorage();

	@Override
	public CompletableFuture<@Nullable VoltAccount> loadAccount(UUID playerId) {
		return CompletableFuture.completedFuture(null);
	}

	@Override
	public CompletableFuture<Void> saveAccount(VoltAccount account) {
		return CompletableFuture.completedFuture(null);
	}
	
	@Override
	public List<UUID> getPlayersOnIP(String ip) {
		return Collections.emptyList();
	}
}
