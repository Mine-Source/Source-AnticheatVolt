package com.sourcevolt.anticheatvolt.common.special;

import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.player.LoginEvent;
import com.sourcevolt.anticheatvolt.api.events.player.LoginEvent.Result;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.account.VoltAccount;
import com.sourcevolt.anticheatvolt.universal.detections.Special;
import com.sourcevolt.anticheatvolt.universal.detections.keys.SpecialKeys;

public class McLeaks extends Special implements Listeners {
	
	public McLeaks() {
		super(SpecialKeys.MC_LEAKS, Materials.SKELETON_SKULL);
	}
	
	@EventListener
	public void onLogin(LoginEvent e) {
		if(!e.getLoginResult().equals(Result.ALLOWED) || !isActive()) // already kicked
			return;
		VoltAccount acc = VoltAccount.get(e.getUUID());
		if(acc.isMcLeaks()) {
			if(automaticPunishmentsEnabled() && getConfig().getBoolean("kick", false)) {
				e.setKickMessage(Messages.getMessage(VoltAccount.get(e.getUUID()), "kick.kicked", "%name%", "Source AnticheatVolt", "%reason%", getName()));
				e.setLoginResult(Result.KICK_BANNED);
			}
		}
	}
}
