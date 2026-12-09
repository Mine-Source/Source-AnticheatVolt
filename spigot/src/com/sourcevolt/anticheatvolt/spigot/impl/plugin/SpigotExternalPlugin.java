package com.sourcevolt.anticheatvolt.spigot.impl.plugin;

import org.bukkit.plugin.Plugin;

import com.sourcevolt.anticheatvolt.api.plugin.ExternalPlugin;

public class SpigotExternalPlugin extends ExternalPlugin {

	private final Plugin pl;
	
	public SpigotExternalPlugin(Plugin plugin) {
		this.pl = plugin;
	}
	
	@Override
	public String getId() {
		return pl.getName();
	}
	
	@Override
	public boolean isEnabled() {
		return pl.isEnabled();
	}

	@Override
	public Object getDefault() {
		return pl;
	}

	@Override
	public String getVersion() {
		return pl.getDescription().getVersion();
	}
}
