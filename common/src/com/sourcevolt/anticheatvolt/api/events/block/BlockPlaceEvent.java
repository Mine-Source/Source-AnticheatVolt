package com.sourcevolt.anticheatvolt.api.events.block;

import com.sourcevolt.anticheatvolt.api.block.Block;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.CancellableEvent;
import com.sourcevolt.anticheatvolt.api.events.PlayerEvent;

public class BlockPlaceEvent extends PlayerEvent implements CancellableEvent {

	private final Block b, oldBlock;
	private boolean cancel;
	
	public BlockPlaceEvent(Player p, Block b, Block oldblock) {
		super(p);
		this.b = b;
		this.oldBlock = oldblock;
	}
	
	public Block getBlock() {
		return b;
	}
	
	public Block getOldBlock() {
		return oldBlock;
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
