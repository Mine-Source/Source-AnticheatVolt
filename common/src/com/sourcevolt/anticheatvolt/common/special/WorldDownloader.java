package com.sourcevolt.anticheatvolt.common.special;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.Messages;
import com.sourcevolt.anticheatvolt.universal.SanctionnerType;
import com.sourcevolt.anticheatvolt.universal.Version;
import com.sourcevolt.anticheatvolt.universal.ban.Ban;
import com.sourcevolt.anticheatvolt.universal.ban.BanManager;
import com.sourcevolt.anticheatvolt.universal.detections.Special;
import com.sourcevolt.anticheatvolt.universal.detections.keys.SpecialKeys;

public class WorldDownloader extends Special implements Listeners {

	public WorldDownloader() {
		super(SpecialKeys.WORLD_DOWNLOADER, Materials.GRASS);
		if(!isActive())
			return;
		Adapter.getAdapter().registerNewIncomingChannel(Version.getVersion().isNewerOrEquals(Version.V1_13) ? "wdl:init" : "WDL|INIT", (p, data) -> {
			if(!isActive())
				return;
			VoltPlayer np = VoltPlayer.getVoltPlayer(p);
			if(np.booleans.get(getKey(), "already-logged", false)) {
				if(automaticPunishmentsEnabled() && getConfig().getBoolean("ban.active", false)) {
					if(!BanManager.banActive) {
						Adapter.getAdapter().getLogger().warn("Cannot ban player " + p.getName() + " for " + getName() + " because ban is NOT config.");
						Adapter.getAdapter().getLogger().warn("Please, enable ban in config and restart your server");
						if(getConfig().getBoolean("kick", true)) {
							p.kick(Messages.getMessage(p, "kick.kicked", "%name%", "SourceAnticheatVolt", "%reason%", getName()));
						}
					} else {
						BanManager.executeBan(Ban.active(p.getUniqueId(), getName(), "SourceAnticheatVolt", SanctionnerType.PLUGIN,
								System.currentTimeMillis() + getConfig().getLong("ban.time", 2629800000l), "world_downloader", p.getIP()));
					}
				} else if(automaticPunishmentsEnabled() && getConfig().getBoolean("kick", true)) {
					p.kick(Messages.getMessage(p, "kick.kicked", "%name%", "SourceAnticheatVolt", "%reason%", getName()));
				}
			}
			np.booleans.set(getKey(), "already-logged", true);
		});
	}

}
