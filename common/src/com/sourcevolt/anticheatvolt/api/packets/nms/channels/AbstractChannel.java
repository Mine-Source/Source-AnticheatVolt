package com.sourcevolt.anticheatvolt.api.packets.nms.channels;

import io.netty.buffer.ByteBuf;

public abstract class AbstractChannel {
	
	public abstract void write(ByteBuf buf);
	
}
