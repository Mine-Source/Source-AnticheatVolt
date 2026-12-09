package com.sourcevolt.anticheatvolt.api.item;

import com.sourcevolt.anticheatvolt.api.impl.server.item.CompensatedMaterial;
import com.sourcevolt.anticheatvolt.universal.Adapter;

public abstract class ItemRegistrar {
	
	/**
	 * Get material's type
	 * (Save in cache if found any of them)
	 * 
	 * @param id the main ID of the material
	 * @param alias All others names that the material can have, according to version
	 * @return the material or {@link #createDefault(String)} result (with given id)
	 */
	public abstract Material get(String id, String... alias);
	
	public Material createDefault(String id) {
		return new CompensatedMaterial(id);
	}
	
	/**
	 * Get item registry instance
	 * To get all material
	 * 
	 * @return item registrar of current adapter
	 */
	public static ItemRegistrar getInstance() {
		return Adapter.getAdapter().getItemRegistrar();
	}
}
