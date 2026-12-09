package com.sourcevolt.anticheatvolt.api.packets.packet.playin;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.universal.Version;

/**
 * This packet is since the 1.17 (include). Before, it will never be called
 * 
 * @author Elikill58
 *
 */
public class NPacketPlayInGround extends NPacketPlayInFlying {
	
	public NPacketPlayInGround() {
		
	}

	@Override
	public void read(PacketSerializer serializer, Version version) {
		super.read(serializer, version); // only has ground value
	}
	
	@Override
	public PacketType getPacketType() {
		return PacketType.Client.GROUND;
	}
}
