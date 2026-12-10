package com.sourcevolt.anticheatvolt.api.events.sourceanticheatvolt;

import java.util.HashMap;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.PlayerEvent;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;

public class PlayerPacketsClearEvent extends PlayerEvent {

	private final VoltPlayer np;
	private final HashMap<PacketType, Integer> packets;
	
	public PlayerPacketsClearEvent(Player p, VoltPlayer np) {
		super(p);
		this.np = np;
		this.packets = new HashMap<>(np.packets);
	}
	
	public VoltPlayer getVoltPlayer() {
		return np;
	}
	
	public HashMap<PacketType, Integer> getPackets(){
		return packets;
	}
}
