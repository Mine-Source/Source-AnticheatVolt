package com.sourcevolt.anticheatvolt.api.protocols;

import com.sourcevolt.anticheatvolt.api.events.packets.PacketReceiveEvent;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketSendEvent;

public interface CheckProcessor {

	/**
	 * Begin the check processor
	 */
	default void begin() {};
	
	/**
	 * Handle a packet when it's received from client. Just check for which type is it
	 * 
	 * @param e the event of the packet
	 */
	default void handlePacketReceived(PacketReceiveEvent e) {}
	
	/**
	 * Handle a packet when it's send from the server to client. Just check for which type is it
	 * 
	 * @param e the event of the packet
	 */
	default void handlePacketSent(PacketSendEvent e) {};
	
	/**
	 * End the check processor
	 */
	default void stop() {};
	
}
