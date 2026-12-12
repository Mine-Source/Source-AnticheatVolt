package com.sourcevolt.anticheatvolt.api;

import com.sourcevolt.anticheatvolt.api.location.World;

public interface VoltObject {
	
	/**
	 * Get default object which is abstracted by SourceAnticheatVolt structure.<p>
	 * For example, when we use {@link World}, beside there is the Spigot/Sponge... world.
	 * We can get the default platform object, in the example, the platform world.
	 * 
	 * @return default object
	 */
	Object getDefault();
}
