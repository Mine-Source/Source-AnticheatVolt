package com.sourcevolt.anticheatvolt.common.commands;

import com.sourcevolt.anticheatvolt.api.colors.ChatColor;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerCommandPreProcessEvent;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory.SourceAnticheatVoltInventory;
import com.sourcevolt.anticheatvolt.api.inventory.InventoryManager;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.permissions.Perm;

public class VoltTpCommand implements Listeners {

	@EventListener
	public void onCommandPreProcess(PlayerCommandPreProcessEvent e) {
		Player p = e.getPlayer();
		if(!e.getCommand().equalsIgnoreCase("volt-tp"))
			return; // not my command -> ignore
		
		if (!Perm.hasPerm(p, Perm.SHOW_ALERT)) { // don't have perm to run this command
			return;
		}
		e.setCancelled(true); // our command
		String[] arg = e.getArgument();
		if(arg.length == 0) {
			Messages.sendMessage(p, "not_forget_player");
			return;
		}
		Player target = Adapter.getAdapter().getPlayer(arg[0]);
		if (target == null) {
			if(arg.length == 1) { // not precise server
				Messages.sendMessage(p, "invalid_player", "%arg%", arg[0]);
			} else {
				p.sendMessage(ChatColor.GREEN + "Teleporting to server " + arg[1] + " ...");
				p.sendToServer(arg[1]);
			}
		} else if(e.isProxy()) {
			if(p.getServerName().equals(target.getServerName()))
				e.setCancelled(false); // must be handled by spigot
			else
				p.sendToServer(target.getServerName()); // tp to server
		} else {
			InventoryManager.open(SourceAnticheatVoltInventory.GLOBAL_PLAYER, p, target);
		}
	}

}
