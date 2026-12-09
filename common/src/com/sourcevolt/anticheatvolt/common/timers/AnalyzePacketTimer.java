package com.sourcevolt.anticheatvolt.common.timers;

import java.util.ArrayList;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.item.ItemBuilder;
import com.sourcevolt.anticheatvolt.api.item.ItemStack;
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
			// Schedule player-state analysis through the Paper entity scheduler.
			Adapter.getAdapter().getScheduler().runEntity(player, () -> analyzePlayer(np, player));
		}
	}

	static boolean isBowInHand(ItemStack item) {
		return item != null && item.getType() != null && item.getType().equals(Materials.BOW);
	}

	static int getTpsAdjustedFlying(int flying, int ping, double[] tps) {
		int divisor = 8;
		if (tps != null && tps.length >= 2 && Double.isFinite(tps[0]) && Double.isFinite(tps[1])
				&& Double.isFinite(tps[1] - tps[0]) && tps[1] - tps[0] > 0.5D) {
			divisor = 9;
		}
		return flying - (Math.max(0, ping) / divisor);
	}

	static int getRegenDamageIterations(int flyingWithPing) {
		return Math.min(Math.max(0, flyingWithPing - 20), 40);
	}

	static int updatedMostClicks(int currentMaximum, int observedClicks) {
		return Math.max(currentMaximum, observedClicks);
	}

	static void updateMostClicksIfAccountReady(NegativityPlayer np, int click) {
		java.util.concurrent.CompletableFuture<NegativityAccount> accountFuture =
				Adapter.getAdapter().getAccountManager().get(np.getUUID());
		// Account loading may involve disk/database I/O. Never join that future
		// from the repeating server-thread timer.
		if (!accountFuture.isDone() || accountFuture.isCompletedExceptionally() || accountFuture.isCancelled()) {
			return;
		}
		NegativityAccount account = accountFuture.getNow(null);
		if (account != null) {
			account.setMostClicksPerSecond(updatedMostClicks(account.getMostClicksPerSecond(), click));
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
		int flyingWithPing = flying - (Math.max(0, ping) / 6);
		if (flyingWithPing > 28) {
			if (isBowInHand(p.getItemInHand()))
				np.flyingReason = FlyingReason.BOW;
			Cheat c = np.flyingReason == null ? null : np.flyingReason.getCheat();
			if (c != null && np.hasDetectionActive(c) && c.checkActive("packet")) {
				double[] allTps = Adapter.getAdapter().getTPS();
				int porcent = UniversalUtils.parseInPorcent(getTpsAdjustedFlying(flyingWithPing, ping, allTps));
				boolean back = Negativity.alertMod(flyingWithPing > 100 ? ReportType.VIOLATION : ReportType.WARNING, p, c, porcent,
						"packet", "Flying in one second: " + flying + ", ping: " + ping,
						c.hoverMsg("packet", "%flying%", flyingWithPing), flyingWithPing / 30);
				if (c.isSetBack() && back) {
					switch (np.flyingReason) {
					case BOW:
						break;
					case EAT:
						if (np.eatMaterial != null) {
							p.getInventory().addItem(ItemBuilder.Builder(np.eatMaterial).build());
							np.eatMaterial = null;
							np.flyingReason = FlyingReason.REGEN;
						}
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
						for (int i = 0; i < getRegenDamageIterations(flyingWithPing); i++) {
							p.damage(0.5);
						}
						break;
					default:
						break;
					}
				}
			}
		}

		int click = np.getClick();
		updateMostClicksIfAccountReady(np, click);
		Cheat.forKey(CheatKeys.AUTO_CLICK).recordData(p.getUniqueId(), AutoClick.CLICKS, click);
		np.lastClick = click;
		np.clearClick();
		np.clearPackets();
	}
}
