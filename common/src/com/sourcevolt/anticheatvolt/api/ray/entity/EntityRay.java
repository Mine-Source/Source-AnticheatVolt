package com.sourcevolt.anticheatvolt.api.ray.entity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.api.entity.EntityType;
import com.sourcevolt.anticheatvolt.api.impl.server.CompensatedWorld;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.location.Vector;
import com.sourcevolt.anticheatvolt.api.location.World;
import com.sourcevolt.anticheatvolt.api.maths.Point;
import com.sourcevolt.anticheatvolt.api.ray.AbstractRay;
import com.sourcevolt.anticheatvolt.api.ray.RayResult;

/**
 * This class is already in work-in-progress. Do NOT use it yet.
 * 
 * @author Elikill58
 *
 * @deprecated don't use this yet
 */
@Deprecated
public class EntityRay extends AbstractRay<EntityRayResult> {

	private final List<Entity> entities, foundedEntities = new ArrayList<>();
	
	protected EntityRay(World w, Location position, Vector vector, int maxDistance, boolean onlyPlayers, List<Entity> bypassEntities, Entity searched) {
		super(w, position, vector, maxDistance);
		if(searched == null) {
			this.entities = new ArrayList<>(((CompensatedWorld) w).getEntities());
			this.entities.removeAll(bypassEntities);
			if(onlyPlayers)
				this.entities.removeIf((et) -> !et.getType().equals(EntityType.PLAYER));
		} else
			this.entities = new ArrayList<>(Arrays.asList(searched));
	}
	
	/**
	 * Get all entities
	 * 
	 * @return all testing entities
	 */
	public List<Entity> getEntities() {
		return entities;
	}
	
	@Override
	protected EntityRayResult createResult(RayResult ray) {
		return new EntityRayResult(this, ray, foundedEntities);
	}
	
	@Override
	protected RayResult tryLocation(Vector v) {
		lastDistance = v.clone().distance(basePosition.toVector()); // check between both distance
		if(lastDistance >= maxDistance)
			return foundedEntities.isEmpty() ? RayResult.TOO_FAR : RayResult.NEEDED_FOUND; // Too far
		testedVec.put(v, Materials.STICK); // don't carrying of which block
		Point point = new Point(v);
		Point pointPos = new Point(position.toVector());
		for(Entity et : new ArrayList<>(entities)) {
			if(et.getBoundingBox().isIn(point)) {
				entities.remove(et);
				foundedEntities.add(et);
			} else {
				double pointDis = et.getBoundingBox().getAllPoints().stream().mapToDouble(p -> p.distance(pointPos)).min().orElse(1);
				if(pointDis < 0.5) {
					entities.remove(et);
					foundedEntities.add(et);
				}
			}
		}
		return entities.isEmpty() ? (foundedEntities.isEmpty() ? RayResult.NEEDED_NOT_FOUND : RayResult.NEEDED_FOUND) : RayResult.CONTINUE;
	}
}
