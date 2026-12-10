package com.sourcevolt.anticheatvolt.api.events.packets;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.CancellableEvent;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;

/**
 * Legacy packet inspection notification.
 *
 * <p>This event is dispatched on the player's entity scheduler after the
 * original inbound packet has already been forwarded to Paper. Its legacy
 * cancellation flag is informational only: it cannot stop Minecraft from
 * processing the packet or suppress the follow-up {@link PacketReceiveEvent}.
 * Use the platform's native cancellable gameplay events for gameplay actions.
 * Only packet-only preflight validation can reject malformed payloads before
 * Paper handles them.</p>
 *
 * <p>Only the Bukkit-free packet preflight policy in the Netty ingress path can
 * currently reject malformed packets before Paper handles them.</p>
 */
public class PacketPreReceiveEvent extends PacketEvent implements CancellableEvent {

	private boolean cancelled = false;
	
	public PacketPreReceiveEvent(NPacket packet, Player p) {
		super(packet, p);
	}

	@Override
	public boolean isCancelled() {
		return cancelled;
	}

	@Override
	public void setCancelled(boolean cancel) {
		this.cancelled = cancel;
	}
}
