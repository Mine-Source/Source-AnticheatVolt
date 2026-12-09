package com.sourcevolt.anticheatvolt.api.packets.packet.playin;

import com.sourcevolt.anticheatvolt.api.block.BlockFace;
import com.sourcevolt.anticheatvolt.api.block.BlockPosition;
import com.sourcevolt.anticheatvolt.api.packets.LocatedPacket;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayIn;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayInBlockDig implements NPacketPlayIn, LocatedPacket {

	public DigAction action;
	public BlockPosition pos;
	public BlockFace face;
	
	public NPacketPlayInBlockDig() {
		
	}
	
	@Override
	public void read(PacketSerializer serializer, Version version) {
		this.action = serializer.getEnum(DigAction.class);
		this.pos = serializer.readBlockPosition(version);
		this.face = BlockFace.getById(serializer.readUnsignedByte());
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
		return PacketType.Client.BLOCK_DIG;
	}
	
	public static enum DigAction {

		START_DIGGING,
		CANCEL_DIGGING,
		FINISHED_DIGGING,
		
		/**
		 * Drop the entire of the item stack
		 */
		DROP_ITEM_STACK,
		
		/**
		 * Drop one item
		 */
		DROP_ITEM,
		
		/**
		 * The finished action can correspond to:<br>
		 * - Shoot arrow<br>
		 * - Finish eating<br>
		 * - Use bucket<br>
		 * - ...
		 */
		FINISH_ACTION,
		
		/**
		 * Action when item is swipped between two item
		 */
		SWAP_ITEM;
		
	}
}
