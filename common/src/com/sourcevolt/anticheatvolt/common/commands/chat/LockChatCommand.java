package com.sourcevolt.anticheatvolt.common.commands.chat;

import com.sourcevolt.anticheatvolt.api.commands.CommandListeners;
import com.sourcevolt.anticheatvolt.api.commands.CommandSender;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerChatEvent;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.permissions.Perm;

public class LockChatCommand implements CommandListeners, Listeners {

	private boolean chatLocked = false;
	
	@Override
	public boolean onCommand(CommandSender sender, String[] arg, String prefix) {
		if(!Perm.hasPerm(sender, Perm.CHAT_LOCK)) {
			Messages.sendMessage(sender, "not_permission");
			return false;
		}
		if(chatLocked) {
			chatLocked = false;
			Messages.broadcastMessage("sourceanticheatvolt.chat.unlocked", "%name%", sender.getName());
		} else {
			chatLocked = true;
			Messages.broadcastMessage("sourceanticheatvolt.chat.locked", "%name%", sender.getName());
		}
		return true;
	}

	@EventListener
	public void onChat(PlayerChatEvent e) {
		if(chatLocked && !Perm.hasPerm(e.getPlayer(), Perm.CHAT_LOCK_BYPASS)) {
			e.setCancelled(true);
			Messages.sendMessage(e.getPlayer(), "sourceanticheatvolt.chat.cant");
		}
	}
}
