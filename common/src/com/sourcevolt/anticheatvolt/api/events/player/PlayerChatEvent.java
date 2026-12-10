package com.sourcevolt.anticheatvolt.api.events.player;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.PlayerEvent;

/**
 * Chat notification emitted from the packet observer.
 *
 * <p>When emitted from the post-forward packet path, cancellation cannot retract
 * the message from the server. Platform chat events are required for actual
 * message cancellation.</p>
 */
public class PlayerChatEvent extends PlayerEvent {
	
	private String message;
	private boolean cancel;
	
	public PlayerChatEvent(Player p, String message) {
		super(p);
		this.message = message;
	}

	public String getMessage() {
		return message;
	}

	/**
	 * Retained for source compatibility; this cannot rewrite the forwarded message.
	 *
	 * @deprecated Use Paper's native chat event to change message content.
	 */
	@Deprecated
	public void setMessage(String message) {
		this.message = message;
	}

	/**
	 * Legacy informational flag; it cannot retract an already-forwarded message.
	 *
	 * @deprecated Use Paper's native chat event to cancel messages.
	 */
	@Deprecated
	public boolean isCancelled() {
		return cancel;
	}

	/**
	 * Retained for source compatibility only.
	 *
	 * @deprecated Use Paper's native chat event to cancel messages.
	 */
	@Deprecated
	public void setCancelled(boolean cancel) {
		this.cancel = cancel;
	}
}
