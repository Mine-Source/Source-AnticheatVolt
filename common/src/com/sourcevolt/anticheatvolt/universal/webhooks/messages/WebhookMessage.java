package com.sourcevolt.anticheatvolt.universal.webhooks.messages;

import java.util.UUID;

import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.api.IKey;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.yaml.Configuration;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.utils.ChatUtils;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class WebhookMessage implements Comparable<WebhookMessage> {

	protected final WebhookMessageType messageType;
	protected final String sender;
	protected final Player concerned;
	protected final Object[] placeholders;
	protected final long date;
	private final @Nullable UUID concernedUUID;
	private final String concernedName, concernedIp, concernedServerName, concernedPlayerVersion;
	private final String concernedServerVersion, concernedWorld, serverTps;
	private final int concernedPing;

	protected WebhookMessage(WebhookMessage original, long date) {
		this.messageType = original.messageType;
		this.concerned = original.concerned;
		this.sender = original.sender;
		this.date = date;
		this.placeholders = original.placeholders;
		this.concernedUUID = original.concernedUUID;
		this.concernedName = original.concernedName;
		this.concernedIp = original.concernedIp;
		this.concernedServerName = original.concernedServerName;
		this.concernedPlayerVersion = original.concernedPlayerVersion;
		this.concernedPing = original.concernedPing;
		this.concernedWorld = original.concernedWorld;
		this.concernedServerVersion = original.concernedServerVersion;
		this.serverTps = original.serverTps;
	}

	public WebhookMessage(WebhookMessageType messageType, Player concerned, String sender, long date, Object... placeholders) {
		this.messageType = messageType;
		this.concerned = concerned;
		this.sender = sender;
		this.date = date;
		this.placeholders = placeholders;

		if (concerned == null) {
			this.concernedUUID = null;
			this.concernedName = "Console";
			this.concernedIp = "-";
			this.concernedServerName = "-";
			this.concernedPlayerVersion = "-";
			this.concernedPing = 0;
			this.concernedWorld = "-";
		} else {
			this.concernedUUID = concerned.getUniqueId();
			this.concernedName = concerned.getName();
			this.concernedIp = concerned.getIP();
			this.concernedServerName = concerned.getServerName();
			this.concernedPlayerVersion = concerned.getPlayerVersion() == null ? "-" : concerned.getPlayerVersion().getName();
			this.concernedPing = concerned.getPing();
			this.concernedWorld = concerned.getWorld() == null ? "-" : concerned.getWorld().getName();
		}
		Adapter adapter = Adapter.getAdapter();
		this.concernedServerVersion = adapter.getServerVersion().getName();
		this.serverTps = String.format("%.3f", adapter.getLastTPS());
	}
	
	/**
	 * Get the message type which correspond to the source of it
	 * 
	 * @return the message type
	 */
	public WebhookMessageType getMessageType() {
		return messageType;
	}
	
	/**
	 * The sender of this message
	 * 
	 * @return the sender or null if sent by console
	 */
	public String getSender() {
		return sender;
	}
	
	/**
	 * The concerned player of the message
	 * 
	 * @return the concerned player
	 */
	public Player getConcerned() {
		return concerned;
	}

	public @Nullable UUID getConcernedUUID() {
		return concernedUUID;
	}

	public String getConcernedName() {
		return concernedName;
	}
	
	/**
	 * Get all messages placeholders
	 * 
	 * @return placeholders
	 */
	public Object[] getPlaceholders() {
		return placeholders;
	}
	
	public long getDate() {
		return date;
	}
	
	/**
	 * Apply all placeholders available for this message
	 * 
	 * @param message the raw message
	 * @return the given message with all replaced object
	 */
	public String applyPlaceHolders(String message) {
		return UniversalUtils.replacePlaceholders(UniversalUtils.replacePlaceholders(message, getPlaceholders()), "%date%", ChatUtils.formatTime(date), "%name%", concernedName,
				"%uuid%", concernedUUID == null ? "-" : concernedUUID.toString(), "%ip%", concernedIp, "%sender%", sender,
				"%server_name%", concernedServerName, "%player_version%", concernedPlayerVersion,
				"%server_version%", concernedServerVersion, "%tps%", serverTps,
				"%ping%", concernedPing, "%world%", concernedWorld);
	}
	
	/**
	 * Combine actual message instance with given one
	 * 
	 * @param msg the message to add
	 * @return the combined object, or null if not combined
	 */
	public @Nullable WebhookMessage combine(WebhookMessage msg) {
		return null;
	}
	
	/**
	 * Know if this type of webhook message can be combined.
	 * 
	 * @return true if can combine
	 */
	public boolean canCombine() {
		return false;
	}
	
	public boolean canBeSend(@Nullable Configuration config) {
		return config != null && config.getBoolean("enabled", true);
	}
	
	@Override
	public int compareTo(WebhookMessage o) {
		return (int) (o.date - date);
	}
	
	public static enum WebhookMessageType implements IKey<WebhookMessageType> {
		ALERT,
		BAN,
		KICK,
		REPORT,
		WARN;
	}
}
