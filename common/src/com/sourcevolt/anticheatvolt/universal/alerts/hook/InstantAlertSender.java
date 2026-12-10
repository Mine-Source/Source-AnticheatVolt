package com.sourcevolt.anticheatvolt.universal.alerts.hook;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.events.sourceanticheatvolt.PlayerCheatAlertEvent;
import com.sourcevolt.anticheatvolt.api.yaml.Configuration;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.alerts.AlertSender;

public class InstantAlertSender extends AlertSender {

	public InstantAlertSender() {
		super("instant", false);
	}
	
	@Override
	public void save() {
		Adapter ada = Adapter.getAdapter();
		Configuration config = ada.getConfig();
		config.set("alert.show.type", name);
		config.save();
	}

	@Override
	public void alert(VoltPlayer np, PlayerCheatAlertEvent alert) {
		SourceAnticheatVolt.sendAlertMessage(np, alert);
	}

}
