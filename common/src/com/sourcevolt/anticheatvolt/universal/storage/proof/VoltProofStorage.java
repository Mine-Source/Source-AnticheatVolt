package com.sourcevolt.anticheatvolt.universal.storage.proof;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Proof;
import com.sourcevolt.anticheatvolt.universal.database.Database;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.storage.proof.database.DatabaseVoltProofStorage;
import com.sourcevolt.anticheatvolt.universal.storage.proof.file.FileVoltProofStorage;

public abstract class VoltProofStorage {

	private static final Map<String, VoltProofStorage> storages = new HashMap<>();
	public static Map<String, VoltProofStorage> getStorages() {
		return storages;
	}
	private static String storageId;
	
	public void enable() {}

	public abstract CompletableFuture<List<Proof>> getProof(UUID playerId);

	public abstract CompletableFuture<List<Proof>> getProofForCheat(UUID playerId, CheatKeys key);

	public abstract void saveProof(Proof proof);

	public void saveProof(List<Proof> proof) {
		proof.forEach(this::saveProof);
	}

	public static VoltProofStorage getStorage() {
		return storages.getOrDefault(storageId, VoidProofStorage.INSTANCE);
	}

	public static void register(String id, VoltProofStorage storage) {
		storages.put(id, storage);
	}

	public static String getStorageId() {
		return storageId;
	}

	public static void setStorageId(String storageId) {
		VoltProofStorage.storageId = storageId;
		getStorage().enable();
	}

	public static void setDefaultStorage(String storageId) {
		VoltProofStorage storage = storages.get(storageId);
		if (storage != null) {
			register("default", storage);
		}
	}

	public static void init() {
		Adapter adapter = Adapter.getAdapter();
		storageId = adapter.getConfig().getString("proofs.storage.id", "file");
		
		VoltProofStorage.register("file", new FileVoltProofStorage(adapter.getDataFolder().toPath().resolve("user").resolve("proof").toFile()));
		if (Database.hasCustom) {
			VoltProofStorage.register("database", new DatabaseVoltProofStorage());
		}
		getStorage().enable();
	}
}
