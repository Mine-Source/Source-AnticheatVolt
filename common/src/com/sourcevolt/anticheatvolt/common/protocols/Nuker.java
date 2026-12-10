package com.sourcevolt.anticheatvolt.common.protocols;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.block.Block;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.block.BlockBreakEvent;
import com.sourcevolt.anticheatvolt.api.events.sourceanticheatvolt.PlayerPacketsClearEvent;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.potion.PotionEffectType;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.api.protocols.CheckConditions;
import com.sourcevolt.anticheatvolt.api.utils.ItemUtils;
import com.sourcevolt.anticheatvolt.common.protocols.data.NukerData;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class Nuker extends Cheat implements Listeners {

	public Nuker() {
		super(CheatKeys.NUKER, CheatCategory.WORLD, Materials.BEDROCK, NukerData::new, CheatDescription.BLOCKS);
	}

	@Check(name = "time", description = "Time between 2 block break", conditions = { CheckConditions.SURVIVAL, CheckConditions.NO_FLY })
	public void onBlockBreakTime(BlockBreakEvent e, VoltPlayer np, NukerData data) {
		Player p = e.getPlayer();
		Block b = e.getBlock();
		if (p.hasPotionEffect(PotionEffectType.HASTE) || b == null || !b.getType().isSolid() || isInstantBlock(b.getType().getId()))
			return;
		int diff = np.getTicks() - data.oldTicks;
		if(diff < 200) {
			data.ticks.add(diff);
		} else // too old
			data.ticks.clear();
		if (data.ticks.size() >= 2 && data.ticks.stream().mapToDouble(a -> a).average().orElse(0.0) <= getConfig().getInt("checks.time.time_ticks", 4) && !ItemUtils.hasDigSpeedEnchant(p.getItemInHand())) {
			boolean mayCancel = SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this, 100 - diff, "time", "Type: " + e.getBlock().getType().getId() + ". Ticks: " + diff + ", olds: " + data.ticks,
					hoverMsg("breaked_in", "%time%", String.format("%.2f", ((double) diff) / 20)));
			if (isSetBack() && mayCancel)
				e.setCancelled(true);
		}
		data.oldTicks = np.getTicks();
	}

	private boolean isInstantBlock(String m) {
		return m.contains("SLIME") || m.contains("TNT") || m.contains("LEAVE") || m.contains("NETHERRACK") || m.contains("BAMBOO") || m.contains("SNOW") || m.contains("KELP") || m.contains("BERRY") || m.contains("BERRIES");
	}

	@Check(name = "packet", description = "Amount of block break packet")
	public void onPacketClear(PlayerPacketsClearEvent e) {
		Player p = e.getPlayer();
		int ping = p.getPing();
		int blockDig = e.getPackets().getOrDefault(PacketType.Client.BLOCK_DIG, 0);
		if (ping < getMaxAlertPing() && (blockDig - (ping / 10)) > 25 && !ItemUtils.hasDigSpeedEnchant(p.getItemInHand()))
			SourceAnticheatVolt.alertMod(blockDig > 200 ? ReportType.VIOLATION : ReportType.WARNING, p, this, UniversalUtils.parseInPorcent(20 + blockDig), "packet", "BlockDig packet: " + blockDig);
	}
}
