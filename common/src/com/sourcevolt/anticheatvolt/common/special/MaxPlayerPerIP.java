package com.sourcevolt.anticheatvolt.common.special;

import java.util.stream.Collectors;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.player.LoginEvent;
import com.sourcevolt.anticheatvolt.api.events.player.LoginEvent.Result;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.account.NegativityAccount;
import com.sourcevolt.anticheatvolt.universal.detections.Special;
import com.sourcevolt.anticheatvolt.universal.detections.keys.SpecialKeys;

public class MaxPlayerPerIP extends Special implements Listeners {
	
	public MaxPlayerPerIP() {
		super(SpecialKeys.MAX_PLAYER_PER_IP, Materials.BOOK);
	}
	
	@EventListener
	public void onConnect(LoginEvent e) {
		if(!e.getLoginResult().equals(Result.ALLOWED) || !isActive() || e.getAddress() == null) // already kicked
			return;
		int currentOnIP = NegativityPlayer.getAllPlayers().values().stream().filter((np) -> np.getPlayer().isOnline() && np.getPlayer().getIP().equals(e.getAddress().getHostAddress()))
					.collect(Collectors.toList()).size();
		if(currentOnIP >= getConfig().getInt("number")) {
			e.setKickMessage(Messages.getMessage(NegativityAccount.get(e.getUUID()), "kick.kicked", "%name%", "Negativity", "%reason%", getName()));
			e.setLoginResult(Result.KICK_BANNED);
		}
	}
}
