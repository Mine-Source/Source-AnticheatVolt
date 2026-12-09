package com.sourcevolt.anticheatvolt.common.protocols.data;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;
import com.sourcevolt.anticheatvolt.common.protocols.SuperKnockback.PacketWaiting;

public class SuperKnockbackData extends CheckData {

	public long actionSneak = 0, timeStop = 0, timeFirstStart = 0, diffAction = 0;
	public PacketWaiting waiting = PacketWaiting.NOTHING;
	
	public SuperKnockbackData(NegativityPlayer np) {
		super(np);
	}
}
