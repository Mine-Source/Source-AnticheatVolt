package com.sourcevolt.anticheatvolt.api.ray.block;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.impl.server.item.CompensatedMaterial;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.location.Vector;
import com.sourcevolt.anticheatvolt.api.location.World;
import com.sourcevolt.anticheatvolt.api.ray.AbstractRay;
import com.sourcevolt.anticheatvolt.api.ray.RayResult;

public class BlockRay extends AbstractRay<BlockRayResult> {
	
	private final List<Material> filter, neededType;
	private final BlockRaySearch search;
	private boolean hasOther = false;
	private List<Vector> positions;
	
	protected BlockRay(World w, Location position, Vector vector, int maxDistance, Material[] neededType, BlockRaySearch search, Material[] filter, boolean ignoreAir, List<Vector> positions) {
		super(w, position, vector, maxDistance);
		this.search = search;
		this.neededType = neededType == null ? null
				: Collections.unmodifiableList(new ArrayList<>(Arrays.asList(neededType.clone())));
		this.filter = new ArrayList<>(Arrays.asList(filter == null ? new Material[0] : filter.clone()));
		if (ignoreAir && !this.filter.contains(new CompensatedMaterial("air"))) {
			this.filter.add(new CompensatedMaterial("air"));
		}
		this.positions = positions == null ? new ArrayList<>() : new ArrayList<>(positions);
	}
	
	/**
	 * Get filter (block which ray pass through)
	 * Contains AIR if "ignoreAir" is on true
	 * 
	 * @return list of filtered material
	 */
	public List<Material> getFilter() {
		return Collections.unmodifiableList(filter);
	}
	
	/**
	 * Get needed material
	 * Return null if you don't search specific material
	 * 
	 * @return searched type
	 */
	public List<Material> getNeededType() {
		return neededType;
	}
	
	/**
	 * Get needed positions
	 * 
	 * @return Return an empty array if there is not any needed positions
	 */
	public List<Vector> getNeededPositions() {
		List<Vector> snapshot = new ArrayList<>(positions.size());
		for (Vector position : positions) {
			snapshot.add(position.clone());
		}
		return Collections.unmodifiableList(snapshot);
	}
	
	@Override
	protected BlockRayResult createResult(RayResult ray) {
		return new BlockRayResult(this, ray, position.getBlock(), hasOther);
	}

	@Override
	protected RayResult tryLocation(Vector v) {
		lastDistance = v.clone().distance(basePosition.toVector()); // check between both distance
		if(lastDistance >= maxDistance)
			return getNeededPositions().isEmpty() ? RayResult.TOO_FAR : RayResult.NEEDED_NOT_FOUND; // Too far
		testedVec.put(v, new CompensatedMaterial("stick")); // will be replaced when getting from exact block
		if(search.equals(BlockRaySearch.POSITION)) {
			int baseX = v.getBlockX(), baseY = v.getBlockY(), baseZ = v.getBlockZ();
			for(Vector vec : positions) {
				if(vec.getBlockX() == baseX && vec.getBlockY() == baseY && vec.getBlockZ() == baseZ) {
					position = new Location(w, vec.getX(), vec.getY(), vec.getZ());
					return RayResult.NEEDED_FOUND;
				}
			}
			return RayResult.CONTINUE;
		}
		Material type = w.getBlockAt(v.clone()).getType();
		testedVec.put(v, type); // changed tested type to the getted one
		if(search.equals(BlockRaySearch.TYPE_SPECIFIC)) {
			if(neededType.contains(type)) {// founded type
				position = new Location(w, v.getX(), v.getY(), v.getZ());
				return RayResult.NEEDED_FOUND;
			}
			return RayResult.CONTINUE;
		} else if(search.equals(BlockRaySearch.TYPE_NOT_AIR)) {
			if(!type.equals(new CompensatedMaterial("air"))) {
				position = new Location(w, v.getX(), v.getY(), v.getZ());
				return RayResult.NEEDED_FOUND;
			}
			return RayResult.CONTINUE;
		}
		if (getFilter().contains(type)) {
			return RayResult.CONTINUE;
		}
		hasOther = true;
		return RayResult.FIND_OTHER;
	}
}
