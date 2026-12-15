package com.sourcevolt.anticheatvolt.common.special;

import java.util.UUID;

import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.player.LoginEvent;
import com.sourcevolt.anticheatvolt.api.events.player.LoginEvent.Result;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.SanctionnerType;
import com.sourcevolt.anticheatvolt.universal.account.VoltAccount;
import com.sourcevolt.anticheatvolt.universal.ban.Ban;
import com.sourcevolt.anticheatvolt.universal.ban.BanManager;
import com.sourcevolt.anticheatvolt.universal.bedrock.BedrockPlayerManager;
import com.sourcevolt.anticheatvolt.universal.detections.Special;
import com.sourcevolt.anticheatvolt.universal.detections.keys.SpecialKeys;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class InvalidName extends Special implements Listeners {

	public InvalidName() {
		super(SpecialKeys.INVALID_NAME, Materials.PAPER);
	}

	@EventListener
	public void onLogin(LoginEvent e) {
		if (!e.getLoginResult().equals(Result.ALLOWED) || !isActive()) // already kicked
			return;
		UUID playerId = e.getUUID();
		VoltAccount account = VoltAccount.get(playerId);
		if (UniversalUtils.isValidName(e.getName())) // valid name, ignoring
			return;
		if (BedrockPlayerManager.isBedrockPlayer(playerId) || couldBeAdded(e.getName())) // bedrock player, we are sure about this
			return;
		// check for ban / kick only if the player is not already banned
		if (automaticPunishmentsEnabled() && getConfig().getBoolean("ban")) {
			if (!BanManager.banActive) {
				Adapter ada = Adapter.getAdapter();
				ada.getLogger().warn("Cannot ban player " + e.getName() + " for " + getName() + " because ban is NOT config.");
				ada.getLogger().warn("Please, enable ban in config and restart your server");
				if (getConfig().getBoolean("kick")) {
					e.setKickMessage(Messages.getMessage(account, "kick.kicked", "%name%", "SourceAnticheatVolt", "%reason%", getName()));
					e.setLoginResult(Result.KICK_OTHER);
				}
			} else {
				BanManager.executeBan(Ban.active(playerId, getName(), "SourceAnticheatVolt", SanctionnerType.PLUGIN, getConfig().getInt("ban.time"), getName(), e.getAddress().getHostAddress()));
				e.setLoginResult(Result.KICK_BANNED);
			}
		} else if (automaticPunishmentsEnabled() && getConfig().getBoolean("kick")) {
			e.setKickMessage(Messages.getMessage(account, "kick.kicked", "%name%", "SourceAnticheatVolt", "%reason%", getName()));
			e.setLoginResult(Result.KICK_OTHER);
		} else
			Adapter.getAdapter().getLogger().info("Player " + e.getName() + " has an invalid name.");
	}
	
	private boolean couldBeAdded(String name) {
		return name.replaceAll("[0-9A-Za-z-_*]{3," + name.length() + "}", "").replace("*", "").replace(".", "").length() > 0;
	}
}
