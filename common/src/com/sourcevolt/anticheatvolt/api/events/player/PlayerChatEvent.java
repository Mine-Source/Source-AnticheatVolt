package com.sourcevolt.anticheatvolt.api.events.player;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.CancellableEvent;
import com.sourcevolt.anticheatvolt.api.events.PlayerEvent;

/**
 * Chat notification emitted from the packet observer.
 *
 * <p>When emitted from the post-forward packet path, cancellation cannot retract
 * the message from the server. Platform chat events are required for actual
 * message cancellation.</p>
 */
public class PlayerChatEvent extends PlayerEvent implements CancellableEvent {
	
	private String message;
	private boolean cancel;
	
	public PlayerChatEvent(Player p, String message) {
		super(p);
		this.message = message;
	}

	public String getMessage() {
		return message;
	}

	public void setMessage(String message) {
		this.message = message;
	}

	@Override
	public boolean isCancelled() {
		return cancel;
	}

	@Override
	public void setCancelled(boolean cancel) {
		this.cancel = cancel;
	}
}
