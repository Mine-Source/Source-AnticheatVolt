package com.sourcevolt.anticheatvolt.api.block;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import com.sourcevolt.anticheatvolt.api.item.Material;

public class BlockChecker {

	private final List<Block> blocks;

	public BlockChecker(List<Block> blocks) {
		this.blocks = blocks;
	}
	
	public BlockChecker(Block... blocks) {
		this.blocks = Arrays.asList(blocks);
	}
	
	public BlockChecker(Block blocks) {
		this.blocks = Arrays.asList(blocks);
	}
	
	public List<Block> getBlocks() {
		return blocks;
	}

	public boolean has(Predicate<Material> checker) {
		for (Block block : blocks) {
			if (checker.test(block.getType())) {
				return true;
			}
		}
		return false;
	}

	public boolean has(Material... types) {
		if (types == null) {
			return false;
		}
		return has(Arrays.stream(types).map(Material::getId).toArray(String[]::new));
	}
	
	public boolean has(String... types) {
		List<String> matchers = normalize(types);
		if (matchers.isEmpty()) {
			return false;
		}
		for (Block block : blocks) {
			String blockId = block.getType().getId().toUpperCase(Locale.ROOT);
			if (matchesAny(blockId, matchers)) {
				return true;
			}
		}
		return false;
	}

	public boolean hasOther(Material... types) {
		if (types == null) {
			return false;
		}
		return hasOther(Arrays.stream(types).map(Material::getId).toArray(String[]::new));
	}
	
	/**
	 * Returns true when at least one block does not match any supplied type.
	 * This is the logical inverse of {@link #has(String...)}.
	 */
	public boolean hasOther(String... types) {
		List<String> matchers = normalize(types);
		if (matchers.isEmpty()) {
			return !blocks.isEmpty();
		}
		for (Block block : blocks) {
			String blockId = block.getType().getId().toUpperCase(Locale.ROOT);
			if (!matchesAny(blockId, matchers)) {
				return true;
			}
		}
		return false;
	}

	private static List<String> normalize(String... types) {
		if (types == null || types.length == 0) {
			return java.util.Collections.emptyList();
		}
		return Arrays.stream(types)
				.filter(type -> type != null && !type.isEmpty())
					.map(type -> type.toUpperCase(Locale.ROOT))
					.collect(Collectors.toList());
	}

	private static boolean matchesAny(String blockId, List<String> matchers) {
		for (String matcher : matchers) {
			if (blockId.equals(matcher) || blockId.contains(matcher)) {
				return true;
			}
		}
		return false;
	}
}
