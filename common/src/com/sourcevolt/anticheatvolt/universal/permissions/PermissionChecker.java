package com.sourcevolt.anticheatvolt.universal.permissions;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;

/**
 * PermissionCheckers are used by SourceAnticheatVolt to determine if a player has the right to do something.
 * Checkers responses are based on their own criteria.
 */
public interface PermissionChecker {

	boolean hasPermission(VoltPlayer player, String permission);
}
