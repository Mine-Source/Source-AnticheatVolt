package com.sourcevolt.anticheatvolt.api.events.negativity;

import java.util.HashMap;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.PlayerEvent;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;

public class PlayerPacketsClearEvent extends PlayerEvent {

	private final NegativityPlayer np;
	private final HashMap<PacketType, Integer> packets;
	
	public PlayerPacketsClearEvent(Player p, NegativityPlayer np) {
		super(p);
		this.np = np;
		this.packets = new HashMap<>(np.packets);
	}
	
	public NegativityPlayer getNegativityPlayer() {
		return np;
	}
	
	public HashMap<PacketType, Integer> getPackets(){
		return packets;
	}
}
