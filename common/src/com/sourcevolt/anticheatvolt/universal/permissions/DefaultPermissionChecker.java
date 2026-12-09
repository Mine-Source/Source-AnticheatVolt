package com.sourcevolt.anticheatvolt.universal.permissions;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;

public class DefaultPermissionChecker implements PermissionChecker {

	@Override
	public boolean hasPermission(NegativityPlayer player, String permission) {
		return player.getPlayer().hasPermission(permission);
	}

}
