package com.sourcevolt.anticheatvolt.api.events.packets;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;

/**
 * Packet inspection notification dispatched after Paper has received the
 * original packet. This event cannot cancel or alter server packet processing.
 */
public class PacketReceiveEvent extends PacketEvent {
	
	public PacketReceiveEvent(NPacket packet, Player p) {
		super(packet, p);
	}
	
	/**
	 * Retained for source compatibility. This method has no effect.
	 *
	 * @deprecated PacketReceiveEvent is informational and is not cancellable.
	 */
	@Deprecated
	public void setCancelled(boolean sanitize) {
		// Intentionally unsupported: the packet has already been processed.
	}
}
