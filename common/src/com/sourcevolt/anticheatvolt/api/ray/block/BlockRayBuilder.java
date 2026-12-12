package com.sourcevolt.anticheatvolt.api.ray.block;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.location.Vector;
import com.sourcevolt.anticheatvolt.api.ray.AbstractRayBuilder;

public class BlockRayBuilder extends AbstractRayBuilder<BlockRayBuilder, BlockRay> {

	private BlockRaySearch search = BlockRaySearch.FILTERED;
	private boolean ignoreAir = true;
	protected Material[] filter = new Material[0], neededType = new Material[0];
	protected List<Vector> positions = new ArrayList<>();
	
	/**
	 * Create a new BlockRayBuilder
	 * 
	 * @param position the started position of ray
	 * @param entity which will give the rotation (and so the vector)
	 */
	public BlockRayBuilder(Location position, @Nullable Entity entity) {
		super(position, entity);
	}
	
	/**
	 * Create a new BlockRayBuilder
	 * 
	 * @param p the player where the ray start
	 */
	public BlockRayBuilder(Player p) {
		super(p);
	}
	
	/**
	 * Create a new BlockRayBuilder
	 * 
	 * @param position the started position of ray
	 * @param vector the direction vector
	 */
	public BlockRayBuilder(Location position, Vector vector) {
		super(position, vector);
	}
	
	/**
	 * Say if we have to ignore air
	 * 
	 * @param air true if the ray ignore air blocks
	 * @return this builder
	 */
	public BlockRayBuilder ignoreAir(boolean air) {
		this.ignoreAir = air;
		this.search = BlockRaySearch.FILTERED;
		return this;
	}
	
	/**
	 * Set a searched type.
	 * Empty materials
	 * 
	 * @param type all searched material
	 * @return this builder
	 */
	public BlockRayBuilder neededType(Material... type) {
		Material[] snapshot = type == null ? new Material[0] : type.clone();
		for (Material material : snapshot) {
			if (material == null) {
				throw new IllegalArgumentException("Searched block materials cannot contain null");
			}
		}
		this.neededType = snapshot;
		this.search = BlockRaySearch.TYPE_SPECIFIC;
		return this;
	}
	
	/**
	 * Edit the filter of ray (block which are ignored)
	 * 
	 * @param filter All transparent type for ray
	 * @return this builder
	 */
	public BlockRayBuilder filter(Material... filter) {
		Material[] snapshot = filter == null ? new Material[0] : filter.clone();
		for (Material material : snapshot) {
			if (material == null) {
				throw new IllegalArgumentException("Transparent block filters cannot contain null");
			}
		}
		this.filter = snapshot;
		this.search = BlockRaySearch.FILTERED;
		return this;
	}
	
	/**
	 * Add searched position.
	 * 
	 * @param vec searched positions
	 * @return this builder
	 */
	public BlockRayBuilder neededPositions(Vector... vec) {
		if (vec == null) {
			throw new IllegalArgumentException("Ray target positions cannot be null");
		}
		return neededPositions(Arrays.asList(vec));
	}
	
	/**
	 * Add searched position.
	 * 
	 * @param vec searched positions
	 * @return this builder
	 */
	public BlockRayBuilder neededPositions(List<Vector> vec) {
		if (vec == null || vec.isEmpty()) {
			throw new IllegalArgumentException("At least one ray target position is required");
		}
		List<Vector> snapshot = new ArrayList<>(vec.size());
		for (Vector target : vec) {
			if (target == null || !Double.isFinite(target.getX())
					|| !Double.isFinite(target.getY()) || !Double.isFinite(target.getZ())) {
				throw new IllegalArgumentException("Ray target positions must be finite and non-null");
			}
			snapshot.add(target.clone());
		}
		this.positions.addAll(snapshot);
		this.search = BlockRaySearch.POSITION;
		return this;
	}
	
	/**
	 * Build BlockRay<br>
	 * Warn: this method have to be runned as sync.
	 * 
	 * @return the block ray
	 */
	@Override
	public BlockRay build() {
		if(search == null || !search.isValid(this))
			throw new IllegalArgumentException("Please check what you set as param before running ray.");
		return new BlockRay(w, position, vector, maxDistance, neededType.clone(), search, filter.clone(), ignoreAir, new ArrayList<>(positions));
	}
}
