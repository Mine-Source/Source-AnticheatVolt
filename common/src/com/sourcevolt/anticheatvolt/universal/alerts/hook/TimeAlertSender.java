package com.sourcevolt.anticheatvolt.universal.alerts.hook;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.events.sourceanticheatvolt.PlayerCheatAlertEvent;
import com.sourcevolt.anticheatvolt.api.yaml.Configuration;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.ScheduledTask;
import com.sourcevolt.anticheatvolt.universal.alerts.AlertSender;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;

public class TimeAlertSender extends AlertSender {

	private ScheduledTask task;
	private int time = 1000;
	
	public TimeAlertSender() {
		super("time", true);
	}
	
	@Override
	public int getDefaultValue() {
		return 1000;
	}
	
	@Override
	public void addOne() {
		time += 1000;
	}
	
	@Override
	public void removeOne() {
		time -= 1000;
	}
	
	@Override
	public int getValue() {
		return time;
	}
	
	@Override
	public String getShowedValue() {
		return (int) (getValue() / 1000) + "s";
	}
	
	@Override
	public void stop() {
		if(task != null)
			task.cancel();
		task = null;
	}
	
	@Override
	public void config(Configuration config) {
		stop();
		time = config.getInt("value", getDefaultValue());
		task = Adapter.getAdapter().getScheduler().runRepeating(() -> {
			new HashMap<>(VoltPlayer.getAllPlayers()).forEach((uuid, np) -> {
				com.sourcevolt.anticheatvolt.api.entity.Player player = np.getPlayer();
				if (player == null) {
					return;
				}
				Adapter.getAdapter().getScheduler().runEntity(player, () -> {
					if (!player.isOnline()) {
						return;
					}
					for (PlayerCheatAlertEvent alert : new ArrayList<>(np.getAlertForAllCheat())) {
						SourceAnticheatVolt.sendAlertMessage(np, alert);
					}
				});
			});
		}, (time * 20) / 1000);
	}
	
	@Override
	public void save() {
		Adapter ada = Adapter.getAdapter();
		Configuration config = ada.getConfig();
		config.set("alert.show.type", name);
		config.set("alert.show.value", time);
		config.save();
	}
	
	@Override
	public void alert(VoltPlayer np, PlayerCheatAlertEvent alert) {
		CheatKeys cheatKey = alert.getCheat().getKey();
		List<PlayerCheatAlertEvent> tempList = np.alertNotShowed.computeIfAbsent(cheatKey, (a) -> new ArrayList<>());
		tempList.add(alert);
		np.alertNotShowed.put(cheatKey, tempList);
	}

}
