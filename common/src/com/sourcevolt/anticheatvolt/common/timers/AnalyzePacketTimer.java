package com.sourcevolt.anticheatvolt.common.timers;

import java.util.ArrayList;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.item.ItemBuilder;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.potion.PotionEffect;
import com.sourcevolt.anticheatvolt.common.protocols.AutoClick;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.FlyingReason;
import com.sourcevolt.anticheatvolt.universal.Negativity;
import com.sourcevolt.anticheatvolt.universal.account.NegativityAccount;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class AnalyzePacketTimer implements Runnable {

	@Override
	public void run() {
		for (NegativityPlayer np : NegativityPlayer.getAllNegativityPlayers()) {
			Player player = np.getPlayer();
			if (player == null) {
				NegativityPlayer.removeFromCache(np.getUUID());
				continue;
			}
			// Player state and Bukkit entity access must run on the player's owning
			// region on Folia. On regular Paper this executes synchronously.
			Adapter.getAdapter().getScheduler().runEntity(player, () -> analyzePlayer(np, player));
		}
	}

	private void analyzePlayer(NegativityPlayer np, Player p) {
		if (!p.isOnline()) {
			NegativityPlayer.removeFromCache(np.getUUID());
			return;
		}
		int ping = p.getPing();
		if (ping == 0)
			ping = 1;

		int flying = np.packets.getOrDefault(PacketType.Client.FLYING, 0);
		int flyingWithPing = flying - (ping / 6);
		if (flyingWithPing > 28) {
			if (p.getItemInHand().getType().equals(Materials.BOW))
				np.flyingReason = FlyingReason.BOW;
			Cheat c = np.flyingReason.getCheat();
			if (np.hasDetectionActive(c) && c.checkActive("packet")) {
				double[] allTps = Adapter.getAdapter().getTPS();
				int porcent = UniversalUtils.parseInPorcent(flyingWithPing - (ping / (allTps[1] - allTps[0] > 0.5 ? 9 : 8)));
				boolean back = Negativity.alertMod(flyingWithPing > 100 ? ReportType.VIOLATION : ReportType.WARNING, p, c, porcent,
						"packet", "Flying in one second: " + flying + ", ping: " + ping,
						c.hoverMsg("packet", "%flying%", flyingWithPing), flyingWithPing / 30);
				if (c.isSetBack() && back) {
					switch (np.flyingReason) {
					case BOW:
						break;
					case EAT:
						p.getInventory().addItem(ItemBuilder.Builder(np.eatMaterial).build());
						break;
					case POTION:
						List<PotionEffect> effects = new ArrayList<>(np.potionEffects);
						for (PotionEffect effect : effects) {
							if (!p.hasPotionEffect(effect.getType())) {
								p.addPotionEffect(effect.getType(), effect.getDuration(), effect.getAmplifier());
								np.potionEffects.remove(effect);
							}
						}
						break;
					case REGEN:
						for (int i = 20; i < flyingWithPing; i++) {
							p.damage(0.5);
						}
						break;
					default:
						break;
					}
				}
			}
		}

		NegativityAccount account = np.getAccount();
		int click = np.getClick();
		if (account.getMostClicksPerSecond() < click) {
			account.setMostClicksPerSecond(click);
		}
		Cheat.forKey(CheatKeys.AUTO_CLICK).recordData(p.getUniqueId(), AutoClick.CLICKS, click);
		np.lastClick = click;
		np.clearClick();
		np.clearPackets();
	}
}
