package com.sourcevolt.anticheatvolt.api.packets.packet.playout;

import java.util.ArrayList;

import com.sourcevolt.anticheatvolt.api.block.BlockPosition;
import com.sourcevolt.anticheatvolt.api.location.Vector;
import com.sourcevolt.anticheatvolt.api.packets.LocatedPacket;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayOut;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayOutExplosion implements NPacketPlayOut, LocatedPacket {

	public double x, y, z, strength;
	public int blockCount;
	public Vector vec;
	public final ArrayList<BlockPosition> affectedBlocks = new ArrayList<>();
	private static final int MAX_AFFECTED_BLOCKS = 4096;

	public NPacketPlayOutExplosion() {

	}

	@Override
	public void read(PacketSerializer serializer, Version version) {
		if (version.isNewerOrEquals(Version.V1_19_3)) {
			this.x = serializer.readDouble();
			this.y = serializer.readDouble();
			this.z = serializer.readDouble();
		} else {
			this.x = serializer.readFloat();
			this.y = serializer.readFloat();
			this.z = serializer.readFloat();
		}
		if (version.isNewerOrEquals(Version.V1_21_11)) {
			this.strength = serializer.readFloat();
			this.blockCount = serializer.readInt();
			if (blockCount < 0 || blockCount > MAX_AFFECTED_BLOCKS) {
				throw new IllegalArgumentException("Invalid modern explosion block count: " + blockCount);
			}
			this.vec = serializer.readBoolean() ? serializer.readDoubleVector() : Vector.ZERO.clone();
			// Modern explosion packets no longer include an explicit affected-block
			// coordinate list; ordinary block updates remain authoritative.
		} else if(version.isNewerOrEquals(Version.V1_21_8)) {
			this.vec = serializer.readDoubleVector();
			// serializer.readVarInt(); // particle ID
			// then particle data
			// final particle sound
		} else {
			this.strength = serializer.readFloat();
			int i = serializer.readVarInt();
			if (i < 0 || i > MAX_AFFECTED_BLOCKS) {
				throw new IllegalArgumentException("Invalid explosion affected-block count: " + i);
			}
			affectedBlocks.ensureCapacity(i);
			for (int b = 0; b < i; b++) {
				int posX = (int) (serializer.readByte() + x);
				int posY = (int) (serializer.readByte() + y);
				int posZ = (int) (serializer.readByte() + z);
				affectedBlocks.add(new BlockPosition(posX, posY, posZ));
			}
			this.vec = serializer.readVector();
		}
	}

	@Override
	public double getX() {
		return x;
	}

	@Override
	public double getY() {
		return y;
	}

	@Override
	public double getZ() {
		return z;
	}

	@Override
	public PacketType getPacketType() {
		return PacketType.Server.EXPLOSION;
	}
}
