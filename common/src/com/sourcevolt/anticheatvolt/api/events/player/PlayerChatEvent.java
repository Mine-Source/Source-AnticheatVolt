package com.sourcevolt.anticheatvolt.api.events.player;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.CancellableEvent;
import com.sourcevolt.anticheatvolt.api.events.PlayerEvent;

/**
 * Chat event bridged from Paper's native chat event.
 *
 * <p>Cancellation and message changes are propagated back to the native event.
 * Async chat callbacks are dispatched on the server thread before returning
 * to the originating chat thread.</p>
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
