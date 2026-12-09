package com.sourcevolt.anticheatvolt.spigot.impl.location;

import org.bukkit.World;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.location.Location;

public class SpigotLocation {

	public static org.bukkit.Location fromCommon(Location loc){
		return new org.bukkit.Location((World) loc.getWorld().getDefault(), loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch());
	}

	public static Location toCommon(org.bukkit.Location loc){
		return new Location(com.sourcevolt.anticheatvolt.api.location.World.getWorld(loc.getWorld().getName()), loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch());
	}

	public static Location toCommon(org.bukkit.Location loc, Player p){
		return new Location(com.sourcevolt.anticheatvolt.api.location.World.getWorld(loc.getWorld().getName()), loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch());
	}
}
