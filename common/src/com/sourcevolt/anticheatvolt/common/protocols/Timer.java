package com.sourcevolt.anticheatvolt.common.protocols;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.GameMode;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.sourceanticheatvolt.PlayerPacketsClearEvent;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.common.protocols.data.TimerData;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class Timer extends Cheat {

	public Timer() {
		super(CheatKeys.TIMER, CheatCategory.MOVEMENT, Materials.PACKED_ICE, TimerData::new);
	}
	
	@Check(name = "packet", description = "Check Y move only")
	public void onPacketClear(PlayerPacketsClearEvent e, TimerData data) {
		HashMap<PacketType, Integer> packets = e.getPackets();
		int flying = packets.getOrDefault(PacketType.Client.FLYING, 0);
		int position = packets.getOrDefault(PacketType.Client.POSITION, 0);
		int look = packets.getOrDefault(PacketType.Client.LOOK, 0);
		int positonLook = packets.getOrDefault(PacketType.Client.POSITION_LOOK, 0);
		int steerVehicle = packets.getOrDefault(PacketType.Client.STEER_VEHICLE, 0);
		int count = flying + look + position + positonLook - steerVehicle;
		if(count < 0)
			return;
		data.timerCount.add(count);
		
		if(data.timerCount.size() > 6) // now we can remove first value (6 secs later)
			data.timerCount.remove(0);
		else // loading seconds
			return;
		double sum = averagePacketsPerWindow(data.timerCount);
		int variation = getConfig().getInt("max_variation");
		Player p = e.getPlayer();
		int MAX = (p.getGameMode().equals(GameMode.CREATIVE) ? 40 : 20);
		int maxVariation = MAX + variation;
		if(maxVariation > sum)// in min/max variations
			return;
		double medianValue = medianPacketsPerWindow(data.timerCount);
		if(medianValue < MAX + 3) // if only one time, and median is safe
			return;
		boolean medianRespect = maxVariation > medianValue;
		int amount = (int) (sum - maxVariation);
		SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this, UniversalUtils.parseInPorcent(100 - (p.getPing() / 100) - (medianRespect ? 15 : -10)), "packet",
				"Flying: " + flying + ", position: " + position + ", look: " + look + ", positionLook: " + positonLook + ", sum: " + sum + ", median: " + medianValue,
				null, amount > 0 ? amount : 1);
	}

	static double averagePacketsPerWindow(List<Integer> counts) {
		if (counts == null || counts.isEmpty()) {
			return 0.0D;
		}
		long total = 0L;
		int samples = 0;
		for (Integer count : counts) {
			if (count != null) {
				total += count;
				samples++;
			}
		}
		return samples == 0 ? 0.0D : (double) total / samples;
	}

	static double medianPacketsPerWindow(List<Integer> counts) {
		if (counts == null || counts.isEmpty()) {
			return 0.0D;
		}
		List<Integer> sorted = new ArrayList<>(counts);
		sorted.removeIf(java.util.Objects::isNull);
		if (sorted.isEmpty()) {
			return 0.0D;
		}
		sorted.sort(Comparator.naturalOrder());
		int middle = sorted.size() / 2;
		if ((sorted.size() & 1) == 1) {
			return sorted.get(middle);
		}
		return (sorted.get(middle - 1) + (double) sorted.get(middle)) / 2.0D;
	}
}
