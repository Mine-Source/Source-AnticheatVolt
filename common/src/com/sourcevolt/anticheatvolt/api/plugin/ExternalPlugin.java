package com.sourcevolt.anticheatvolt.api.plugin;

import com.sourcevolt.anticheatvolt.api.VoltObject;

public abstract class ExternalPlugin implements VoltObject {
	
	public abstract String getId();
	
	/**
	 * Check if the plugin is enabled
	 *
	 * @return true if the plugin is enabled
	 */
	public abstract boolean isEnabled();
	
	public abstract String getVersion();
}
