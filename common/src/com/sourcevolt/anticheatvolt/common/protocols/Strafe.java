package com.sourcevolt.anticheatvolt.common.protocols;

import static com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys.STRAFE;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.player.PlayerMoveEvent;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.api.protocols.CheckConditions;
import com.sourcevolt.anticheatvolt.common.protocols.data.EmptyData;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;

public class Strafe extends Cheat implements Listeners {

	public Strafe() {
		super(STRAFE, Cheat.CheatCategory.MOVEMENT, Materials.IRON_INGOT, EmptyData::new, CheatDescription.NO_FIGHT);
	}

	@Check(name = "direction", description = "Check for impossible direction change.", conditions = {
			CheckConditions.SURVIVAL, CheckConditions.NO_FLY, CheckConditions.NO_GROUND, CheckConditions.NO_USE_TRIDENT,
			CheckConditions.NO_ELYTRA, CheckConditions.NO_FALL_LESS_BLOCK })
	public void onPlayerMove(PlayerMoveEvent e, VoltPlayer np) {
		if (e.isMovePosition()) {
			final double deltaX = Math.abs(np.delta.getX());
			final double deltaZ = Math.abs(np.delta.getZ());

			final double lastDeltaX = Math.abs(np.lastDelta.getX());
			final double lastDeltaZ = Math.abs(np.lastDelta.getZ());

			final double deltaXZ = Math.hypot(deltaX, deltaZ);
			final double lastDeltaXZ = Math.hypot(lastDeltaX, lastDeltaZ);

			final double accelerationX = deltaX - lastDeltaX;
			final double accelerationZ = deltaZ - lastDeltaZ;

			final double accelerationXZ = Math.hypot(accelerationX, accelerationZ);

			final double speedAcceleration = Math.abs(deltaXZ - lastDeltaXZ) * 100;

			if (accelerationXZ > 0.1 && speedAcceleration < 1 && e.getFrom().getY() > e.getTo().getY()) {
				SourceAnticheatVolt.alertMod(ReportType.WARNING, e.getPlayer(), this, 100, "direction",
						"deltaXZ: " + deltaXZ + ", lastDeltaXZ: " + lastDeltaXZ + ", speed: " + speedAcceleration
								+ ", accelerationXZ: " + accelerationXZ);
			}
		}
	}
}