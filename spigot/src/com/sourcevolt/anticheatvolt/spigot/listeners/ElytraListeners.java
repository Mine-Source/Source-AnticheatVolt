package com.sourcevolt.anticheatvolt.spigot.listeners;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityToggleGlideEvent;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;

public class ElytraListeners implements Listener {
	
	@EventHandler
	public void onGlide(EntityToggleGlideEvent e) {
		if(!e.isGliding() && e.getEntity() instanceof Player)
			VoltPlayer.getCached(e.getEntity().getUniqueId()).addInvincibilityTicks(5, "Glide");
	}
}
