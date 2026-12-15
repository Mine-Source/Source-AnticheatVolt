package com.sourcevolt.anticheatvolt.common.protocols;

import static com.sourcevolt.anticheatvolt.universal.detections.keys.CheatKeys.AIR_PLACE;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.StringJoiner;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.block.Block;
import com.sourcevolt.anticheatvolt.api.block.BlockFace;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.block.BlockPlaceEvent;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.protocols.Check;
import com.sourcevolt.anticheatvolt.api.protocols.CheckConditions;
import com.sourcevolt.anticheatvolt.common.protocols.data.EmptyData;
import com.sourcevolt.anticheatvolt.universal.SourceAnticheatVolt;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.report.ReportType;

public class AirPlace extends Cheat {

	public static final List<BlockFace> BLOCK_FACES = Arrays.asList(BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST);

	public AirPlace() {
		super(AIR_PLACE, CheatCategory.WORLD, Materials.GLASS_BOTTLE, EmptyData::new, CheatDescription.BLOCKS);
	}

	@Check(name = "block-around", description = "Check blocks around", conditions = { CheckConditions.SURVIVAL })
	public void onPlaceBlock(BlockPlaceEvent e, VoltPlayer np) {
		Player p = e.getPlayer();
		Block theBlock = e.getBlock();
		long rewindTimestamp = np.getPingedTimestampNanos();
		Optional<Block> historicalTarget = p.getWorld().getBlockAtAtTime(
				theBlock.getX(), theBlock.getY(), theBlock.getZ(), rewindTimestamp);
		// Do not substitute the live server block when the player's historical
		// view is unknown; doing so can create false positives under latency.
		if (e.isCancelled() || historicalTarget.isEmpty()
				|| !historicalTarget.get().getType().equals(Materials.AIR)) return;
		Material type = theBlock.getType();
		if(type.equals(Materials.WATER_LILY))
			return;
		StringJoiner blockNames = new StringJoiner(", ");
		for(BlockFace face : BLOCK_FACES) {
			Block b = theBlock.getRelative(face);
			Optional<Block> historical = p.getWorld().getBlockAtAtTime(b.getX(), b.getY(), b.getZ(), rewindTimestamp);
			if (historical.isEmpty()) return;
			String name = historical.get().getType().getId();
			if(name.contains("STAIRS") || !(name.contains("AIR") || name.contains("WATER") || name.contains("LAVA") || name.contains("CAVE")))
				return;
			blockNames.add(face.name().toLowerCase(Locale.ROOT) + ": " + name);
		}

		boolean mayCancel = SourceAnticheatVolt.alertMod(ReportType.WARNING, p, this, 100, "block-around", "Blocks: " + blockNames.toString(), new CheatHover.Literal("Any block around the placed block"), 2);
		if (mayCancel && isSetBack())
			e.setCancelled(true);
	}
}
