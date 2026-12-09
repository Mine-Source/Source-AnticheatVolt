package com.sourcevolt.anticheatvolt.api;

import com.sourcevolt.anticheatvolt.api.location.World;

public interface NegativityObject {
	
	/**
	 * Get default object which is abstracted by Negativity structure.<p>
	 * For example, when we use {@link World}, beside there is the Spigot/Sponge... world.
	 * We can get the default platform object, in the example, the platform world.
	 * 
	 * @return default object
	 */
	Object getDefault();
}
