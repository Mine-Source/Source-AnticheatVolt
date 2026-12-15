package com.sourcevolt.anticheatvolt.universal.storage.account;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.account.VoltAccount;
import com.sourcevolt.anticheatvolt.universal.database.Database;
import com.sourcevolt.anticheatvolt.universal.storage.account.database.DatabaseVoltAccountStorage;
import com.sourcevolt.anticheatvolt.universal.storage.account.file.FileVoltAccountStorage;

public abstract class VoltAccountStorage {

	private static final Map<String, VoltAccountStorage> storages = new HashMap<>();
	private static String storageId;
	
	public void enable() {}

	public abstract CompletableFuture<@Nullable VoltAccount> loadAccount(UUID playerId);

	public abstract CompletableFuture<Void> saveAccount(VoltAccount account);

	public CompletableFuture<VoltAccount> getOrCreateAccount(UUID playerId) {
		return loadAccount(playerId).thenApply(existingAccount -> existingAccount == null ? new VoltAccount(playerId) : existingAccount);
	}

	public abstract List<UUID> getPlayersOnIP(String ip);

	public static VoltAccountStorage getStorage() {
		return storages.getOrDefault(storageId, VoidAccountStorage.INSTANCE);
	}

	public static void register(String id, VoltAccountStorage storage) {
		storages.put(id, storage);
	}

	public static String getStorageId() {
		return storageId;
	}

	public static void setStorageId(String storageId) {
		VoltAccountStorage.storageId = storageId;
		getStorage().enable();
	}

	public static void setDefaultStorage(String storageId) {
		VoltAccountStorage storage = storages.get(storageId);
		if (storage != null) {
			register("default", storage);
		}
	}

	public static void init() {
		Adapter adapter = Adapter.getAdapter();
		storageId = adapter.getConfig().getString("accounts.storage.id");
		
		VoltAccountStorage.register("file", new FileVoltAccountStorage(new File(adapter.getDataFolder(), "user")));
		if (Database.hasCustom) {
			VoltAccountStorage.register("database", new DatabaseVoltAccountStorage());
		}
		getStorage().enable();
	}
}
