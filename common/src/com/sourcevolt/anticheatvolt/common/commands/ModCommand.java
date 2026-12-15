package com.sourcevolt.anticheatvolt.common.commands;

import com.sourcevolt.anticheatvolt.api.commands.CommandListeners;
import com.sourcevolt.anticheatvolt.api.commands.CommandSender;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory.SourceAnticheatVoltInventory;
import com.sourcevolt.anticheatvolt.api.inventory.InventoryManager;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.permissions.Perm;

public class ModCommand implements CommandListeners {

	@Override
	public boolean onCommand(CommandSender sender, String[] arg, String prefix) {
		if(!Perm.hasPerm(sender, Perm.MOD)) {
			Messages.sendMessage(sender, "not_permission");
			return false;
		}
		if(!(sender instanceof Player)) {
			Messages.sendMessage(sender, "only_player");
			return false;
		}
		InventoryManager.open(SourceAnticheatVoltInventory.MOD, (Player) sender);
		return false;
	}
}
