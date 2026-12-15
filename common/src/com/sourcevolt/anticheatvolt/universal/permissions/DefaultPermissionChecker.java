package com.sourcevolt.anticheatvolt.universal.permissions;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;

public class DefaultPermissionChecker implements PermissionChecker {

	@Override
	public boolean hasPermission(VoltPlayer player, String permission) {
		return player.getPlayer().hasPermission(permission);
	}

}
