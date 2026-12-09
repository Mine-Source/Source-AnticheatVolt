package com.sourcevolt.anticheatvolt.api.block;

import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.location.Vector;
import com.sourcevolt.anticheatvolt.api.location.World;

public class BlockPosition {

	private int x, y, z;
	
	public BlockPosition(int x, int y, int z) {
		this.x = x;
		this.y = y;
		this.z = z;
	}
	
	public BlockPosition(Location loc) {
		this(loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
	}
	
	public BlockPosition(Vector loc) {
		this(loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
	}
	
	public int getX() {
		return x;
	}
	
	public int getY() {
		return y;
	}
	
	public int getZ() {
		return z;
	}
	
	public Location toLocation(World w) {
		return new Location(w, x, y, z);
	}
	
	@Override
	public String toString() {
		return "BlockPosition{x=" + x + ",y=" + y + ",z=" + z + "}";
	}
}
