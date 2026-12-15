package com.sourcevolt.anticheatvolt.universal.webhooks;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.yaml.Configuration;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.webhooks.messages.WebhookMessage;
import com.sourcevolt.anticheatvolt.universal.webhooks.messages.WebhookMessage.WebhookMessageType;

public abstract class Webhook {

	protected static final ExecutorService executor = Executors.newSingleThreadExecutor((r) -> {
		Thread thread = new Thread(r, "anticheatvolt-webhook");
		thread.setDaemon(true);
		return thread;
	});

	protected final String name;
	protected final Configuration config;
	protected final List<WebhookMessage> queue = new ArrayList<>();
	protected boolean enabled = true;
	protected long time = 0, cooldown = 0, timeWaitCooldown = 0;

	public Webhook(String name, Configuration config) {
		this.name = name;
		this.config = config;
		this.enabled = config.getBoolean("enabled", true);
		this.cooldown = config.getLong("cooldown", 0);
	}

	/**
	 * Close webhook
	 */
	public void close() {
		if (!executor.isShutdown())
			executor.shutdown();
	}

	/**
	 * Get the webhook name
	 * 
	 * @return webhook name
	 */
	public String getWebhookName() {
		return name;
	}

	/**
	 * Add message to queue of given webhook
	 * 
	 * @param msg the message to send
	 */
	public void addToQueue(WebhookMessage msg) {
		if (msg == null || !enabled || !msg.canBeSend(config.getSection("messages." + msg.getMessageType().name().toLowerCase(Locale.ROOT))))
			return;
		synchronized (queue) {
			queue.add(msg); // maybe another that can be combined will come
		}
	}

	/**
	 * Run queue each seconds.
	 */
	public void runQueue() {
		if (time > System.currentTimeMillis() || !enabled) // should skip
			return;
		time = System.currentTimeMillis() + cooldown;

		List<WebhookMessage> messages;
		synchronized (queue) {
			messages = new ArrayList<>(queue);
			queue.clear();
		}
		if (messages.isEmpty()) {
			return;
		}
		messages.sort(Comparator.naturalOrder());

		List<WebhookMessage> combinedMessages = new ArrayList<>();
		// firstly, combine all
		while (!messages.isEmpty()) {
			WebhookMessage msg = messages.remove(0);
			if (!messages.isEmpty()) { // removed is last
				List<WebhookMessage> toRemove = new ArrayList<>();
				for (int i = 0; i < messages.size(); i++) {
					if (messages.size() <= i)
						break;
					WebhookMessage other = messages.get(i);
					WebhookMessage third = msg.combine(other);
					if (third != null) {
						msg = third;
						toRemove.add(other);
					}
				}
				messages.removeAll(toRemove);
			}
			combinedMessages.add(msg);
		}
		for(Entry<WebhookMessageType, Map<Player, List<WebhookMessage>>> entries : combinedMessages.stream().collect(Collectors.groupingBy(WebhookMessage::getMessageType, Collectors.groupingBy(WebhookMessage::getConcerned, Collectors.toList()))).entrySet()) {
			if (time > System.currentTimeMillis())
				return;
			entries.getValue().forEach((p, web) -> send(entries.getKey(), p, web));
		}

	}

	/**
	 * Send the given message with adapted style to own webhook
	 * 
	 * @param msg the message to send
	 */
	public void send(WebhookMessageType type, Player p, List<WebhookMessage> msg) {
		if (!config.getBoolean("messages." + type.name().toLowerCase(Locale.ROOT) + ".enabled", true))
			return;
		try {
			executor.execute(() -> sendAsync(type, p, msg));
		} catch (Exception e) {
			String playerName = msg.isEmpty() ? "unknown" : msg.get(msg.size() - 1).getConcernedName();
			Adapter.getAdapter().getLogger().printError("Error while executing async webhook message about " + playerName, e);
		}
	}

	/**
	 * Send test message to webhook
	 * 
	 * @param asker Who ask for webhook ping
	 * @return true if the message is well sent
	 */
	public abstract boolean ping(String asker);

	/**
	 * Clean all data for the given player. Called when the player left.
	 * 
	 * @param p the player that left
	 */
	public void clean(Player p) {
		if (p == null) {
			return;
		}
		synchronized (queue) {
			queue.removeIf(message -> p.getUniqueId().equals(message.getConcernedUUID()));
		}
	}

	protected abstract void sendAsync(WebhookMessageType type, Player p, List<WebhookMessage> msg);
}
