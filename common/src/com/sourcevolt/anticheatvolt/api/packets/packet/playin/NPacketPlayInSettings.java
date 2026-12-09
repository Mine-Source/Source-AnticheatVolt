package com.sourcevolt.anticheatvolt.api.packets.packet.playin;

import com.sourcevolt.anticheatvolt.api.inventory.Hand;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayIn;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayInSettings implements NPacketPlayIn {

	public String locale;
	public int viewDistance;
	public Hand mainHand = Hand.MAIN;
	public int displayedSkinParts;
	public ChatMode chatMode;

	@Override
	public void read(PacketSerializer serializer, Version v) {
		this.locale = serializer.readString(v.isNewerOrEquals(Version.V1_21_8) ? 16 : v.isNewerOrEquals(Version.V1_16) ? 256 : (v.isNewerOrEquals(Version.V1_12) ? 16 : 7));
		this.viewDistance = serializer.readByte();
		this.chatMode = serializer.getEnum(ChatMode.class);
		serializer.readBoolean(); // read some unused part
		this.displayedSkinParts = serializer.readUnsignedByte();
		if (v.isNewerOrEquals(Version.V1_9))
			this.mainHand = serializer.readVarInt() == 0 ? Hand.OFF : Hand.MAIN;
	}

	@Override
	public PacketType getPacketType() {
		return PacketType.Client.SETTINGS;
	}

	public static enum ChatMode {
		ENABLED, COMMAND_ONLY, HIDDEN;
	}
}
