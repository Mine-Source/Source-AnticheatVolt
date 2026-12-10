package com.sourcevolt.anticheatvolt.common.inventories.holders.admin;

import java.util.HashMap;

import com.sourcevolt.anticheatvolt.api.inventory.VoltHolder;
import com.sourcevolt.anticheatvolt.universal.alerts.AlertSender;

public class AdminAlertHolder extends VoltHolder {

	private final HashMap<Integer, AlertSender> alertSender = new HashMap<>();

	public AlertSender getAlertSender(int i) {
		return alertSender.get(i);
	}
	
	public void add(int slot, AlertSender as) {
		alertSender.put(slot, as);
	}
}
