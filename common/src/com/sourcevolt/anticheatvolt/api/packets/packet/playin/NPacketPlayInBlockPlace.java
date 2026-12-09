package com.sourcevolt.anticheatvolt.api.packets.packet.playin;

import com.sourcevolt.anticheatvolt.api.block.BlockFace;
import com.sourcevolt.anticheatvolt.api.block.BlockPosition;
import com.sourcevolt.anticheatvolt.api.inventory.Hand;
import com.sourcevolt.anticheatvolt.api.packets.LocatedPacket;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayIn;
import com.sourcevolt.anticheatvolt.universal.Version;

/**
 * Block place packet. Sometimes named "UseItemOn".<br>
 * Some field are not present, such as:<br>
 * - sequence (int) : no use, no description<br>
 * 
 */
public class NPacketPlayInBlockPlace implements NPacketPlayIn, LocatedPacket {

	public Hand hand = Hand.MAIN;
	/**
	 * This is no longer present since 1.21
	 */
	public BlockFace face;
	/**
	 * This is no longer present since 1.21
	 */
	public BlockPosition pos;
	/**
	 * This is no longer present since 1.21
	 */
	public boolean insideBlock;
	/**
	 * This is no longer present since 1.21
	 */
	public float cursorX, cursorY, cursorZ;
	public float yaw, pitch;

	public NPacketPlayInBlockPlace() {

	}

	@Override
	public void read(PacketSerializer serializer, Version version) {
		if (version.isNewerOrEquals(Version.V1_21)) {
			this.hand = serializer.getEnum(Hand.class);
			serializer.readVarInt(); // sequence
			this.yaw = serializer.readFloat();
			this.pitch = serializer.readFloat();
		} else {
			if (version.isNewerOrEquals(Version.V1_14))
				this.hand = serializer.getEnum(Hand.class);
			this.pos = serializer.readBlockPosition(version);
			this.face = BlockFace.getById(serializer.readUnsignedByte());
			if (version.isNewerOrEquals(Version.V1_9) && !version.isNewerOrEquals(Version.V1_14)) // between 1.9 to 1.13
				this.hand = serializer.getEnum(Hand.class);
			if (version.equals(Version.V1_8)) {
				serializer.readItemStack(version); // skip item index
				this.cursorX = serializer.readUnsignedByte() / 16.0F;
				this.cursorY = serializer.readUnsignedByte() / 16.0F;
				this.cursorZ = serializer.readUnsignedByte() / 16.0F;
			} else {
				this.cursorX = serializer.readFloat();
				this.cursorY = serializer.readFloat();
				this.cursorZ = serializer.readFloat();
			}
			if (version.isNewerOrEquals(Version.V1_13))
				this.insideBlock = serializer.readBoolean();
		}
	}
	
	@Override
	public boolean hasLocation() {
		return pos != null && LocatedPacket.super.hasLocation();
	}

	@Override
	public double getX() {
		return pos.getX();
	}

	@Override
	public double getY() {
		return pos.getY();
	}

	@Override
	public double getZ() {
		return pos.getZ();
	}

	@Override
	public PacketType getPacketType() {
		return PacketType.Client.BLOCK_PLACE;
	}
}
