package com.sourcevolt.anticheatvolt.api.events.block;

import com.sourcevolt.anticheatvolt.api.block.Block;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.CancellableEvent;
import com.sourcevolt.anticheatvolt.api.events.PlayerEvent;

public class BlockBreakEvent extends PlayerEvent implements CancellableEvent {

	private final Block b;
	private boolean cancel;
	
	public BlockBreakEvent(Player p, Block b) {
		super(p);
		this.b = b;
	}
	
	public Block getBlock() {
		return b;
	}

	@Override
	public boolean isCancelled() {
		return cancel;
	}

	@Override
	public void setCancelled(boolean cancel) {
		this.cancel = cancel;
	}
}
