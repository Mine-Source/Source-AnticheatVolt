package com.sourcevolt.anticheatvolt.common.protocols.data;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.protocols.CheckData;

public class AutoStealData extends CheckData {

	public long invClick = 0;
	public boolean invWas = false;
	public int invSlot = 0;
	public Material invItem = null;
	
	public AutoStealData(NegativityPlayer np) {
		super(np);
	}
}
