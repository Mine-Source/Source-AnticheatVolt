package com.sourcevolt.anticheatvolt.common.protocols;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.colors.ChatColor;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerMoveEvent;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.common.protocols.data.EmptyData;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;
import com.sourcevolt.anticheatvolt.universal.verif.VerifData;
import com.sourcevolt.anticheatvolt.universal.verif.VerifData.DataType;
import com.sourcevolt.anticheatvolt.universal.verif.data.DataCounter;
import com.sourcevolt.anticheatvolt.universal.verif.data.FloatDataCounter;

public class NoPitchLimit extends Cheat {

	public static final DataType<Float> PITCH = new DataType<Float>("pitch", "Pitch", () -> new FloatDataCounter());

	public NoPitchLimit() {
		super(CheatKeys.NO_PITCH_LIMIT, CheatCategory.PLAYER, Materials.SKELETON_SKULL, EmptyData::new, CheatDescription.VERIF);
	}

	@Check(name = "head-mov", description = "Check head movement")
	public void headMov(PlayerMoveEvent e) {
		Player p = e.getPlayer();
		float pitch = p.getLocation().getPitch();
		recordData(p.getUniqueId(), PITCH, pitch);
		if (Math.abs(pitch) > 90) {
			if (SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this,
					UniversalUtils.parseInPorcent(pitch < 0 ? pitch * -1 : pitch), "head-mov",
					"Strange head movements: " + pitch) && isSetBack())
				e.setCancelled(true);
		}
	}

	@Override
	public String makeVerificationSummary(VerifData data, VoltPlayer np) {
		DataCounter<Float> counter = data.getData(PITCH);
		return ChatColor.color("&6Pitch &7Min: " + String.format("%.2f", counter.getMin()) + "&7, Max: "
				+ String.format("%.2f", counter.getMax()) + " &8(Normal when -90 < pitch < 90)");
	}
}
