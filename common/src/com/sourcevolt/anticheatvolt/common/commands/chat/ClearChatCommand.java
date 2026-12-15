package com.sourcevolt.anticheatvolt.common.commands.chat;

import com.sourcevolt.anticheatvolt.api.commands.CommandListeners;
import com.sourcevolt.anticheatvolt.api.commands.CommandSender;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.permissions.Perm;

public class ClearChatCommand implements CommandListeners {

	@Override
	public boolean onCommand(CommandSender sender, String[] arg, String prefix) {
		if(!Perm.hasPerm(sender, Perm.CHAT_CLEAR)) {
			Messages.sendMessage(sender, "not_permission");
			return false;
		}
		for(int i = 0; i < 100; i++)
			Adapter.getAdapter().broadcastMessage("  ");
		Messages.broadcastMessage("sourceanticheatvolt.chat.cleared_broadcast", "%name%", sender.getName());
		Messages.sendMessage(sender, "sourceanticheatvolt.chat.cleared", "%amount%", Adapter.getAdapter().getOnlinePlayers().size());
		return true;
	}

}
