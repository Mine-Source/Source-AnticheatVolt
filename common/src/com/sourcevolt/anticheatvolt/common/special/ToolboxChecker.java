package com.sourcevolt.anticheatvolt.common.special;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerConnectEvent;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.packets.BedrockClientData;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.account.VoltAccount;
import com.sourcevolt.anticheatvolt.universal.bedrock.BedrockPlayerManager;
import com.sourcevolt.anticheatvolt.universal.detections.Special;
import com.sourcevolt.anticheatvolt.universal.detections.keys.SpecialKeys;
import com.sourcevolt.anticheatvolt.universal.logger.Debug;

public class ToolboxChecker extends Special implements Listeners {

	public ToolboxChecker() {
		super(SpecialKeys.TOOLBOX_CHECKER, Materials.CHEST);
	}

	@EventListener
	public void onConnect(PlayerConnectEvent e) {
		Player p = e.getPlayer();
		BedrockClientData data = BedrockPlayerManager.getBedrockClientData(p.getUniqueId());
		if (data == null)
			return; // not bedrock -> can't use toolbox
		if (!data.getDeviceOs().isPhone()) {
			Adapter.getAdapter().debug(Debug.CHECK, "Not phone");
			return;
		}
		if (data.getDeviceModel() == null) {
			Adapter.getAdapter().debug(Debug.CHECK, "Device model unknown");
			return;
		}
		String modelName = data.getDeviceModel();
		Pattern pattern = Pattern.compile("^([^\\s]+)");
		Matcher matcher = pattern.matcher(modelName);
		matcher.find();
		modelName = modelName.substring(matcher.start(), matcher.end());
		if (modelName.toLowerCase().equals(modelName) || isForbiddenName(modelName)) {
			if(automaticPunishmentsEnabled() && getConfig().getBoolean("kick", false)) {
				p.kick(Messages.getMessage(VoltAccount.get(p.getUniqueId()), "kick.kicked", "%name%", "SourceAnticheatVolt", "%reason%", getName()));
			} else
				Adapter.getAdapter().getLogger().info("Player " + p.getName() + " just joined with toolbox.");
		} else
			Adapter.getAdapter().debug(Debug.CHECK, "Not invalid name: " + modelName);
	}

	private boolean isForbiddenName(String modelName) {
		return getConfig().getStringList("forbidden-name").stream().filter(modelName::equals).count() > 0;
	}
}
