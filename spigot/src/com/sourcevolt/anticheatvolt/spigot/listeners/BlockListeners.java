package com.sourcevolt.anticheatvolt.spigot.listeners;

import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import com.sourcevolt.anticheatvolt.api.entity.Player;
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
}
