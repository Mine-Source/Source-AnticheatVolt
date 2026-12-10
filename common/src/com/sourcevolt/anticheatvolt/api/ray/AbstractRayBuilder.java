package com.sourcevolt.anticheatvolt.api.ray;

import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.location.Vector;
import com.sourcevolt.anticheatvolt.api.location.World;

public abstract class AbstractRayBuilder<T extends AbstractRayBuilder<T, R>, R extends AbstractRay<? extends AbstractRayResult<?>>> {

	protected final World w;
	protected final Location position;
	protected Vector vector = Vector.ZERO;
	protected int maxDistance = 10;
	
	/**
	 * Create a new RayBuilder
	 * 
	 * @param position the started position of ray
	 * @param entity which will give the rotation (and so the vector)
	 */
	public AbstractRayBuilder(Location position, @Nullable Entity entity) {
		if (position == null || position.getWorld() == null) {
			throw new IllegalArgumentException("Ray origin must have a world");
		}
		this.position = position.clone().add(0, 0.5, 0);
		this.w = position.getWorld();
		if (entity != null) {
			Vector rotation = entity.getRotation();
			this.vector = rotation == null ? Vector.ZERO : rotation.clone();
		}
	}
	
	/**
	 * Create a new RayBuilder
	 * 
	 * @param p the player where the ray start
	 */
	public AbstractRayBuilder(Player p) {
		//NegativityPlayer np = NegativityPlayer.getNegativityPlayer(p);
		Location eyeLocation = p == null ? null : p.getEyeLocation();
		if (eyeLocation == null || eyeLocation.getWorld() == null) {
			throw new IllegalArgumentException("Ray player must have a valid eye location");
		}
		this.position = eyeLocation.clone();
		this.w = this.position.getWorld();
		Vector rotation = p.getRotation();
		this.vector = rotation == null ? Vector.ZERO : rotation.clone();
	}
	
	/**
	 * Create a new RayBuilder
	 * 
	 * @param position the started position of ray
	 * @param vector the direction vector
	 */
	public AbstractRayBuilder(Location position, Vector vector) {
		if (position == null || position.getWorld() == null) {
			throw new IllegalArgumentException("Ray origin must have a world");
		}
		this.position = position.clone();
		this.w = position.getWorld();
		this.vector = vector == null ? Vector.ZERO : vector.clone();
	}
	
	/**
	 * Edit the vector which correspond to ray direction
	 * 
	 * @param vec the new direction vector
	 * @return this builder
	 */
	public T vector(Vector vec) {
		this.vector = vec == null ? Vector.ZERO : vec.clone();
		return (T) this;
	}

	/**
	 * Change the max ray distance
	 * 
	 * @param max the max distance of ray
	 * @return this builder
	 */
	public T maxDistance(int max) {
		this.maxDistance = max;
		return (T) this;
	}
	
	/**
	 * Build BlockRay<br>
	 * Warn: this method have to be runned as sync.
	 * 
	 * @return the block ray
	 */
	public abstract R build();
}
