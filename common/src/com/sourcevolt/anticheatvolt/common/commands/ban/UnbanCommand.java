package com.sourcevolt.anticheatvolt.common.commands.ban;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.sourcevolt.anticheatvolt.api.commands.CommandListeners;
import com.sourcevolt.anticheatvolt.api.commands.CommandSender;
import com.sourcevolt.anticheatvolt.api.commands.TabListeners;
import com.sourcevolt.anticheatvolt.api.entity.OfflinePlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.ban.BanManager;
import com.sourcevolt.anticheatvolt.universal.ban.BanResult;
import com.sourcevolt.anticheatvolt.universal.ban.BanResult.BanResultType;
import com.sourcevolt.anticheatvolt.universal.permissions.Perm;

public class UnbanCommand implements CommandListeners, TabListeners {

	@Override
	public boolean onCommand(CommandSender sender, String[] arg, String prefix) {
		if(!Perm.hasPerm(sender, Perm.UNBAN)) {
			Messages.sendMessage(sender, "not_permission");
			return false;
		}
		if (arg.length == 0) {
			Messages.sendMessage(sender, "unban.help");
			return false;
		}

		OfflinePlayer cible = Adapter.getAdapter().getOfflinePlayer(arg[0]);
		if (cible == null || !cible.hasPlayedBefore()) {
			Messages.sendMessage(sender, "invalid_player", "%arg%", arg[0]);
			return false;
		}

		if (!BanManager.isBanned(cible.getUniqueId()) && !BanManager.getProcessorId().equalsIgnoreCase("command")) {
			Messages.sendMessage(sender, "unban.not_banned", "%name%", cible.getName());
			return false;
		}

		BanResult revokedBan = BanManager.revokeBan(cible.getUniqueId());
		if (revokedBan.isSuccess()) {
			Messages.sendMessage(sender, "unban.well_unban", "%name%", cible.getName());
			return true;
		} else {
			if(revokedBan.getResultType().equals(BanResultType.ALREADY_UNBANNED))
				Messages.sendMessage(sender, "unban.not_banned", "%name%", cible.getName());
			else
				Messages.sendMessage(sender, "unban.fail_unban", "%name%", cible.getName(), "%reason%", revokedBan.getResultType().getName());
			return false;
		}
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, String[] arg, String prefix) {
		List<String> suggestions = new ArrayList<>();
		if (arg.length == 1) {
			// /nunban |
			for (Player p : Adapter.getAdapter().getOnlinePlayers()) {
				if (prefix.isEmpty() || p.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
					suggestions.add(p.getName());
				}
			}
		}
		return suggestions;
	}
}
