package com.sourcevolt.anticheatvolt.spigot.listeners;

import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.event.EventPriority;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.movement.BlockPlacementHistory;
import com.sourcevolt.anticheatvolt.api.events.EventManager;
import com.sourcevolt.anticheatvolt.api.events.block.BlockPlaceEvent;
import com.sourcevolt.anticheatvolt.spigot.impl.block.SpigotBlock;
import com.sourcevolt.anticheatvolt.spigot.impl.entity.SpigotEntityManager;

public class BlockListeners implements Listener {

	@EventHandler
	public void onBlockBreak(org.bukkit.event.block.BlockBreakEvent e) {
		Player p = SpigotEntityManager.getPlayer(e.getPlayer());
		com.sourcevolt.anticheatvolt.api.events.block.BlockBreakEvent event =
				new com.sourcevolt.anticheatvolt.api.events.block.BlockBreakEvent(p, new SpigotBlock(e.getBlock()));
		EventManager.callEvent(event);
		if (event.isCancelled()) {
			e.setCancelled(true);
		}
	}

	@EventHandler
	public void onBlockPlace(org.bukkit.event.block.BlockPlaceEvent e) {
		Player p = SpigotEntityManager.getPlayer(e.getPlayer());
		Block b = e.getBlock();
		BlockPlaceEvent event = new BlockPlaceEvent(p, new SpigotBlock(b), new SpigotBlock(e.getBlockAgainst()));
		EventManager.callEvent(event);
		if(event.isCancelled())
			e.setCancelled(event.isCancelled());
	}
	/**
	 * Replicate committed block changes into nearby players' independent
	 * histories. The timestamp is server-owned and shared by the fan-out.
	 */
	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void recordBlockBreak(org.bukkit.event.block.BlockBreakEvent e) {
		recordNearbyBlockChange(e.getBlock(), e.getBlock().getType().name(), "AIR");
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void recordBlockPlace(org.bukkit.event.block.BlockPlaceEvent e) {
		org.bukkit.entity.Player player = e.getPlayer();
		NegativityPlayer state = NegativityPlayer.getCached(player.getUniqueId());
		if (state != null) {
			org.bukkit.Location location = player.getLocation();
			Block placed = e.getBlockPlaced();
			state.blockPlacementHistory.add(new BlockPlacementHistory.Frame(System.nanoTime(),
					location.getWorld().getName(), placed.getType().name(),
					placed.getX(), placed.getY(), placed.getZ(),
					location.getX(), location.getY(), location.getZ(),
					location.getYaw(), location.getPitch(), player.isOnGround()));
		}
		recordNearbyBlockChange(e.getBlockPlaced(), e.getBlockReplacedState().getType().name(), e.getBlockPlaced().getType().name());
	}

	private void recordNearbyBlockChange(Block block, String before, String after) {
		org.bukkit.World world = block.getWorld();
		long timestamp = System.nanoTime();
		int x = block.getX(), y = block.getY(), z = block.getZ();
		for (org.bukkit.entity.Player viewer : Bukkit.getOnlinePlayers()) {
			if (viewer.hasMetadata("NPC") || viewer.getWorld() != world
					|| viewer.getLocation().distanceSquared(block.getLocation()) > 1024.0D) {
				continue;
			}
			com.sourcevolt.anticheatvolt.api.entity.Player wrapped = SpigotEntityManager.getPlayer(viewer);
			if (wrapped == null || wrapped.getWorld() == null) continue;
			wrapped.getWorld().getReplicationHistory().recordBlock(
					world.getName(), x, y, z, before, after, timestamp);
		}
	}

}
