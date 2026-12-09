package com.sourcevolt.anticheatvolt.api.impl.server.item;

import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.json.JSONObject;

public class JsonMaterial extends Material {

	private JSONObject json;
	
	public JsonMaterial(JSONObject json) {
		this.json = json;
	}
	
	@Override
	public boolean isSolid() {
		return (boolean) json.get("diggable");
	}

	@Override
	public boolean isTransparent() {
		return (boolean) json.get("transparent");
	}

	@Override
	public String getId() {
		return json.get("name").toString();
	}

	@Override
	public Object getDefault() {
		return this;
	}
	
	@Override
	public String toString() {
		return "JsonMaterial{id=" + getId() + "}";
	}
}
