package com.sourcevolt.anticheatvolt.universal.account;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.AccountUpdateMessage;
import com.sourcevolt.anticheatvolt.universal.pluginMessages.VoltMessagesManager;
import com.sourcevolt.anticheatvolt.universal.storage.account.VoltAccountStorage;

public class SimpleAccountManager extends VoltAccountManager {

	protected final Map<UUID, VoltAccount> accounts = Collections.synchronizedMap(new HashMap<>());
	private final Map<UUID, CompletableFuture<VoltAccount>> pendingRequests = Collections.synchronizedMap(new HashMap<>());
	private final boolean persistent;

	public SimpleAccountManager(boolean persistent) {
		this.persistent = persistent;
	}

	@Override
	public CompletableFuture<VoltAccount> get(UUID accountId) {
		synchronized (pendingRequests) {
			VoltAccount existingAccount = accounts.get(accountId);
			if (existingAccount != null) {
				return CompletableFuture.completedFuture(existingAccount);
			}
			CompletableFuture<VoltAccount> pendingRequest = pendingRequests.get(accountId);
			if (pendingRequest != null) {
				return pendingRequest;
			}

			CompletableFuture<VoltAccount> loadFuture = VoltAccountStorage.getStorage().getOrCreateAccount(accountId);
			pendingRequests.put(accountId, loadFuture);
			loadFuture.whenComplete((account, throwable) -> {
				synchronized (pendingRequests) {
					// A dispose/update may have invalidated this load while I/O was
					// running. Never let an obsolete completion replace newer state.
					if (pendingRequests.get(accountId) != loadFuture) {
						return;
					}
					pendingRequests.remove(accountId);
					if (throwable == null && account != null) {
						accounts.put(accountId, account);
						return;
					}
				}

				if (throwable != null) {
					Adapter.getAdapter().getLogger().printError("Account loading completed exceptionally:", throwable);
				}
			});
			return loadFuture;
		}
	}

	@Override
	public CompletableFuture<Void> save(UUID accountId) {
		if (persistent) {
			VoltAccount existingAccount = accounts.get(accountId);
			if (existingAccount != null) {
				return VoltAccountStorage.getStorage().saveAccount(existingAccount);
			}
		}
		return CompletableFuture.completedFuture(null);
	}

	@Override
	public void update(VoltAccount account) {
		synchronized (pendingRequests) {
			// An authoritative update supersedes any older asynchronous load.
			pendingRequests.remove(account.getPlayerId());
			accounts.put(account.getPlayerId(), account);
		}
	}

	@Nullable
	@Override
	public VoltAccount dispose(UUID accountId) {
		synchronized (pendingRequests) {
			pendingRequests.remove(accountId);
			return accounts.remove(accountId);
		}
	}

	public static class Proxy extends SimpleAccountManager {

		public Proxy() {
			super(false);
		}
	}

	public static class Server extends SimpleAccountManager {

		private final Consumer<byte[]> updateMessageSender;

		public Server(Consumer<byte[]> updateMessageSender) {
			super(true);
			this.updateMessageSender = updateMessageSender;
		}

		public void sendAccountToProxy(UUID accountId) throws IOException {
			VoltAccount account = accounts.get(accountId);
			if (account != null) {
				sendAccountToProxy(account);
			}
		}

		public void sendAccountToProxy(VoltAccount account) throws IOException {
			byte[] rawMessage = VoltMessagesManager.writeMessage(new AccountUpdateMessage(account));
			updateMessageSender.accept(rawMessage);
		}
	}
}
