package com.sourcevolt.anticheatvolt.common.protocols;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerMoveEvent;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.potion.PotionEffect;
import com.sourcevolt.anticheatvolt.api.potion.PotionEffectType;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.api.protocols.CheckConditions;
import com.sourcevolt.anticheatvolt.common.protocols.data.EmptyData;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class FastLadder extends Cheat {

	public FastLadder() {
		super(CheatKeys.FAST_LADDER, CheatCategory.MOVEMENT, Materials.LADDER, EmptyData::new);
	}

	@Check(name = "distance", description = "Check Y move only", conditions = { CheckConditions.SURVIVAL, CheckConditions.NO_ELYTRA, CheckConditions.NO_FLY,
			CheckConditions.NO_LIQUID_AROUND })
	public void onPlayerMove(PlayerMoveEvent e, VoltPlayer np) {
		Player p = e.getPlayer();
		Location loc = p.getLocation().clone();
		if (!loc.getBlock().getType().equals(Materials.LADDER)){
			np.isOnLadders = false;
			return;
		}
		if (!np.isOnLadders) {
			np.isOnLadders = true;
			return;
		}
		if(p.hasPotionEffect(PotionEffectType.JUMP))
			return;
		for (PotionEffect pe : p.getActivePotionEffect())
			if (pe.getType().equals(PotionEffectType.SPEED) && pe.getAmplifier() > 2)
				return;
		Location from = e.getFrom(), to = e.getTo();
		Location fl = from.clone().sub(to);
		double distance = to.toVector().distance(from.toVector());
		int nbLadder = 0;
		Location tempLoc = loc.clone();
		while(tempLoc.getBlock().getType() == Materials.LADDER) {
			nbLadder++;
			tempLoc.sub(0, 1, 0);
		}
		if (distance > 0.23 && distance < 3.8 && nbLadder > 2 && loc.add(0, 1, 0).getBlock().getType().getId().contains("LADDER")) {
			boolean mayCancel = SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this, UniversalUtils.parseInPorcent(distance * 350), "distance",
					"On ladders. Distance from/to : " + distance + ". Number Ladder: " + nbLadder, hoverMsg("main", "%nb%", nbLadder));
			if (isSetBack() && mayCancel)
				e.setTo(e.getFrom().clone().add(fl.getX() / 2, (fl.getY() / 2) + 0.5, fl.getZ()));
		}
	}
}
