package com.sourcevolt.anticheatvolt.common.protocols;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketReceiveEvent;
import com.sourcevolt.anticheatvolt.api.inventory.Hand;
import com.sourcevolt.anticheatvolt.api.item.ItemStack;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInBlockPlace;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.common.protocols.data.FastPlaceData;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class FastPlace extends Cheat implements Listeners {

	public FastPlace() {
		super(CheatKeys.FAST_PLACE, CheatCategory.WORLD, Materials.DIRT, FastPlaceData::new, CheatDescription.BLOCKS);
	}

	@Check(name = "time", description = "Time between 2 place")
	public void onBlockPlace(PacketReceiveEvent e, VoltPlayer np, FastPlaceData data) {
		Player p = e.getPlayer();
		NPacket packet = e.getPacket();
		int actual = np.getTicks();
		if (packet.getPacketType().isFlyingPacket()) {
			int diff = actual - data.lastTick;
			if(diff > 20)
				data.times.clear();
		} else if (packet instanceof NPacketPlayInBlockPlace) {
			NPacketPlayInBlockPlace place = (NPacketPlayInBlockPlace) packet;
			ItemStack item = place.hand == null || place.hand.equals(Hand.MAIN) ? p.getItemInHand() : p.getItemInOffHand();
			if(item == null || !item.getType().isSolid())
				return; // can't be placed
			int diff = actual - data.lastTick;
			data.times.add(diff);
			double sum = (double) data.times.stream().mapToInt(Integer::intValue).sum() / data.times.size();
			if (data.times.size() > 2 && sum < getConfig().getDouble("checks.time.time_ticks", 3) && diff < 5) {
					boolean mayCancel = SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this, UniversalUtils.parseInPorcent(100 - diff * (1 / sum)), "time",
							"Diff: " + diff + ", times: " + data.times);
					if (isSetBack() && mayCancel)
						e.setCancelled(true);
			}
			data.lastTick = actual;
		}
	}
}
