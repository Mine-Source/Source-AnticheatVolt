package com.sourcevolt.anticheatvolt.api.packets.packet.playin;

import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.location.World;
import com.sourcevolt.anticheatvolt.api.packets.LocatedPacket;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.nms.PacketSerializer;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacketPlayIn;
import com.sourcevolt.anticheatvolt.universal.Version;

public class NPacketPlayInFlying implements NPacketPlayIn, LocatedPacket {

	public double x, y, z;
	public float yaw, pitch;
	public boolean hasPos = false, hasLook = false, isGround = false;
	
	public NPacketPlayInFlying() {
		
	}
	
	@Override
	public void read(PacketSerializer serializer, Version version) {
		this.isGround = serializer.readUnsignedByte() != 0;
	}
	
	@Override
	public boolean hasLocation() {
		return hasPos;
	}
	
	/**
	 * Warn: THIS CAN RETURN NULL.<br>
	 * If return a {@link Location} object but only according to {@link #hasPos} and {@link #hasLook} values.<br>
	 * If only has look, if will only return null because others values will be totally bugged
	 * 
	 * @param w the world on the location
	 * @return a location or null
	 */
	@Override
	public Location getLocation(World w) {
		if(hasPos && hasLook) // if fully move
			return new Location(w, x, y, z, yaw, pitch);
		else if(hasPos) // if just walk
			return new Location(w, x, y, z);
		else
			return null; // no real location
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
		return PacketType.Client.FLYING;
	}
	
	@Override
	public String toString() {
		return getPacketType().getPacketName() + "{location=" + getLocation(null) + ",ground=" + isGround + "}";
	}
}
