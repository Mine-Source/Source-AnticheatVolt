package com.sourcevolt.anticheatvolt.api.impl.proxy.item;

import com.sourcevolt.anticheatvolt.api.impl.server.item.CompensatedMaterial;
import com.sourcevolt.anticheatvolt.api.item.ItemRegistrar;
import com.sourcevolt.anticheatvolt.api.item.Material;

public class ProxyItemRegistrar extends ItemRegistrar {

	private static ProxyItemRegistrar instance = new ProxyItemRegistrar();
	public static ProxyItemRegistrar getInstance() {
		return instance;
	}
	
	@Override
	public Material get(String id, String... alias) {
		return new CompensatedMaterial(id);
	}
}
