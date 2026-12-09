package com.sourcevolt.anticheatvolt.common.protocols;

import java.util.Arrays;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerInteractEvent;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerMoveEvent;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.api.protocols.CheckConditions;
import com.sourcevolt.anticheatvolt.common.protocols.data.ElytraFlyData;
import com.sourcevolt.anticheatvolt.universal.Negativity;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class ElytraFly extends Cheat implements Listeners {

	private final List<Material> interactBypassTypes = Arrays.asList(Materials.FIREWORK, Materials.TRIDENT);
	
	public ElytraFly() {
		super(CheatKeys.ELYTRA_FLY, CheatCategory.COMBAT, Materials.ELYTRA, ElytraFlyData::new, CheatDescription.VERIF);
	}

	@Check(name = "diff-y", description = "Get move after a tick", conditions = { CheckConditions.ELYTRA, CheckConditions.SURVIVAL, CheckConditions.NO_USE_TRIDENT })
	public void onMove(PlayerMoveEvent e, NegativityPlayer np, ElytraFlyData data) {
		Player p = e.getPlayer();
		
		if (p.isOnGround())
			data.useBypass = false;

		double diffYtoFromBasic = e.getTo().getY() - e.getFrom().getY();
		double diffYtoFrom = diffYtoFromBasic - Math.abs(e.getTo().getDirection().getY());
		if (diffYtoFrom > 0.1 && !data.useBypass) {
			int amount = (int) (diffYtoFrom * 10);
			if(amount == 0)
				amount = 1;
			Negativity.alertMod(ReportType.WARNING, p, this, UniversalUtils.parseInPorcent(diffYtoFrom * 80), "diff-y", "Diff basic: " + diffYtoFromBasic + ", diff from: " + diffYtoFrom, null, amount);
		}
	}

	@EventListener
	public void onInteract(PlayerInteractEvent e) {
		Player p = e.getPlayer();
		if (e.getAction().name().contains("RIGHT_CLICK") && p.hasElytra() && p.getItemInHand() != null && interactBypassTypes.contains(p.getItemInHand().getType())) {
			NegativityPlayer.getNegativityPlayer(p).<ElytraFlyData>getCheckData(this).useBypass = true;
		}
	}
}
