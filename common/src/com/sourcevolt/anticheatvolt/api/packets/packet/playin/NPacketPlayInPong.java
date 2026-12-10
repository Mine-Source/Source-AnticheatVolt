package com.sourcevolt.anticheatvolt.api.packets.packet.playin;

import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayIn;
import com.sourcevolt.anticheatvolt.universal.Version;

/**
 * For 1.16 and lower, this is the "PacketPlayInTransaction" packet.
 * 
 * @author Elikill58
 */
public class NPacketPlayInPong implements NPacketPlayIn {

	public long id;

	public NPacketPlayInPong() {
	}

	@Override
	public void read(PacketSerializer serializer, Version v) {
		if (v.isNewerOrEquals(Version.V1_17)) {
			this.id = serializer.readInt();
		} else if (v.isNewerOrEquals(Version.V1_9)) {
			this.id = serializer.readUnsignedByte();
		} else {
			this.id = serializer.readByte();
		}
		

	    // 1.8 fields
	    //serializer.readShort();
	    //serializer.readByte();
		
	    // 1.9 & more fields
	    //serializer.readShort();
	    //serializer.readBoolean();
	}

	@Override
	public PacketType getPacketType() {
		return PacketType.Client.PONG;
	}

}
