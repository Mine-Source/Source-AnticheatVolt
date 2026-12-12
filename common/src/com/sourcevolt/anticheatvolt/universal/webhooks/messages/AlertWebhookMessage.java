package com.sourcevolt.anticheatvolt.universal.webhooks.messages;

import java.util.Objects;

import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.yaml.Configuration;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class AlertWebhookMessage extends WebhookMessage {

	private final long amount;
	private final int reliability;
	private final Cheat cheat;
	
	public AlertWebhookMessage(WebhookMessageType messageType, Player concerned, String sender, long date, long amount, int reliability, Cheat cheat) {
		super(messageType, concerned, sender, date);
		this.amount = amount;
		this.reliability = reliability;
		this.cheat = cheat;
	}
	
	private AlertWebhookMessage(AlertWebhookMessage original, long date, long amount, int reliability) {
		super(original, date);
		this.amount = amount;
		this.reliability = reliability;
		this.cheat = original.cheat;
	}

	public long getAmount() {
		return amount;
	}
	
	public Cheat getCheat() {
		return cheat;
	}
	
	public int getReliability() {
		return reliability;
	}
	
	@Override
	public AlertWebhookMessage combine(WebhookMessage msg) {
		if(!(msg instanceof AlertWebhookMessage))
			return null;
		AlertWebhookMessage o = (AlertWebhookMessage) msg;
		if(o.cheat == cheat && Objects.equals(getConcernedUUID(), o.getConcernedUUID()) && messageType.equals(o.messageType))
			return new AlertWebhookMessage(this, Math.max(this.date, o.date), amount + o.amount, UniversalUtils.parseInPorcent(Math.max(this.reliability, o.reliability) + o.amount));
		return null;
	}

	@Override
	public boolean canCombine() {
		return true;
	}
	
	@Override
	public int compareTo(WebhookMessage o) {
		if(!(o instanceof AlertWebhookMessage))
			return -1;
		AlertWebhookMessage m = (AlertWebhookMessage) o;
		if(getReliability() != m.getReliability()) {
			return m.getReliability() - getReliability();
		}
		if(getAmount() != m.getAmount()) {
			return (int) (m.getAmount() - getAmount());
		}
		return super.compareTo(o);
	}
	
	@Override
	public String applyPlaceHolders(String message) {
		return UniversalUtils.replacePlaceholders(super.applyPlaceHolders(message), "%amount%", amount, "%reliability%", reliability, "%cheat%", cheat.getName());
	}
	
	@Override
	public boolean canBeSend(@Nullable Configuration config) {
		return super.canBeSend(config) && config.getInt("reliability_need", 90) <= this.reliability && config.getInt("amount_need", 1) <= this.amount;
	}
}
