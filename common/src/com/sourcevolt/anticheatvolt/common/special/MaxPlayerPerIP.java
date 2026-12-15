package com.sourcevolt.anticheatvolt.common.special;

import java.util.stream.Collectors;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.player.LoginEvent;
import com.sourcevolt.anticheatvolt.api.events.player.LoginEvent.Result;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.account.VoltAccount;
import com.sourcevolt.anticheatvolt.universal.detections.Special;
import com.sourcevolt.anticheatvolt.universal.detections.keys.SpecialKeys;

public class MaxPlayerPerIP extends Special implements Listeners {
	
	public MaxPlayerPerIP() {
		super(SpecialKeys.MAX_PLAYER_PER_IP, Materials.BOOK);
	}

	static boolean shouldKick(int currentOnIP, int maximum) {
		return currentOnIP >= maximum;
	}
	
	@EventListener
	public void onConnect(LoginEvent e) {
		if(!e.getLoginResult().equals(Result.ALLOWED) || !isActive() || e.getAddress() == null) // already kicked
			return;
		int currentOnIP = VoltPlayer.getAllPlayers().values().stream().filter((np) -> np.getPlayer().isOnline() && np.getPlayer().getIP().equals(e.getAddress().getHostAddress()))
					.collect(Collectors.toList()).size();
		if(automaticPunishmentsEnabled() && shouldKick(currentOnIP, getConfig().getInt("number"))) {
			e.setKickMessage(Messages.getMessage(VoltAccount.get(e.getUUID()), "kick.kicked", "%name%", "SourceAnticheatVolt", "%reason%", getName()));
			e.setLoginResult(Result.KICK_BANNED);
		}
	}
}
