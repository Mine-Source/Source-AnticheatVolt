package com.sourcevolt.anticheatvolt.common.protocols;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.events.packets.PacketReceiveEvent;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.packets.PacketType;
import com.sourcevolt.anticheatvolt.api.packets.packet.NPacket;
import com.sourcevolt.anticheatvolt.api.packets.packet.playin.NPacketPlayInFlying;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.api.protocols.CheckConditions;
import com.sourcevolt.anticheatvolt.common.protocols.data.MotionData;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;

public class Motion extends Cheat {

	public Motion() {
		super(CheatKeys.MOTION, CheatCategory.MOVEMENT, Materials.ANDESITE, MotionData::new);
	}

	@Check(name = "y-motion", description = "Consistent y-axis motions", conditions = { CheckConditions.NO_FLY,
			CheckConditions.NO_CLIMB_BLOCK, CheckConditions.NO_USE_JUMP_BOOST, CheckConditions.NO_USE_ELEVATOR,
			CheckConditions.NO_USE_TRIDENT })
	public void onReceivePacket(PacketReceiveEvent e, VoltPlayer np, MotionData data) {
		NPacket pa = e.getPacket();
		PacketType type = pa.getPacketType();
		if (!type.isFlyingPacket() || !(pa instanceof NPacketPlayInFlying))
			return;
		NPacketPlayInFlying flying = (NPacketPlayInFlying) pa;
		if (!flying.hasPos)
			return;

		double lastDeltaY = np.lastDelta.getY();
		double deltaY = np.delta.getY();

		if (deltaY == 0)
			return;

		double offset = Math.abs(deltaY) / Math.abs(lastDeltaY);

		if (offset == 1) {
			if (++data.buffer > 5) {
				if (SourceAnticheatVolt.alertMod(ReportType.WARNING, e.getPlayer(), this,
						UniversalUtils.parseInPorcent(90 + data.buffer), "y-motion",
						"Offset: " + offset + ", deltaY: " + deltaY + ", lastDeltaY: " + lastDeltaY, null,
						data.buffer - 4) && isSetBack())
					e.setCancelled(true);
			}
		} else {
			data.buffer = 0;
		}
	}
}
