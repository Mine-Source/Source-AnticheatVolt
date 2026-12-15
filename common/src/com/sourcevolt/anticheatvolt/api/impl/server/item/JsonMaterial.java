package com.sourcevolt.anticheatvolt.api.impl.server.item;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.json.JSONArray;
import com.sourcevolt.anticheatvolt.api.json.JSONObject;

/** Material entry backed by the versioned minecraft-data block registry. */
public class JsonMaterial extends Material {

    private final JSONObject json;
    private final ConcurrentMap<Integer, String> blockDataCache = new ConcurrentHashMap<>();

    public JsonMaterial(JSONObject json) {
        this.json = json;
    }

    @Override
    public boolean isSolid() {
        // Diggability is a mining/tool property, not a collision property:
        // water and torches are diggable while bedrock is not. Use the
        // registry's collision-shape classification instead.
        Object boundingBox = json.get("boundingBox");
        if (boundingBox == null) {
            // Older/custom registry fixtures may not expose collision metadata.
            return Boolean.TRUE.equals(json.get("diggable"));
        }
        return !"empty".equalsIgnoreCase(boundingBox.toString());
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

    /**
     * Reconstructs a namespaced block-data string from this block's exact
     * protocol state ID. Returns null when the registry entry is incomplete.
     */
    public String getBlockData(int stateId) {
        int minStateId = integer("minStateId");
        int maxStateId = integer("maxStateId");
        if (stateId < minStateId || stateId > maxStateId) return null;
        return blockDataCache.computeIfAbsent(stateId, this::decodeBlockData);
    }

    private String decodeBlockData(int stateId) {
        Object rawStates = json.get("states");
        if (!(rawStates instanceof JSONArray)) return null;
        JSONArray states = (JSONArray) rawStates;
        if (states.isEmpty()) return "minecraft:" + getId();

        int remaining = stateId - integer("minStateId");
        String[] values = new String[states.size()];
        String[] names = new String[states.size()];

        // Minecraft's state IDs enumerate the last declared property fastest.
        for (int i = states.size() - 1; i >= 0; i--) {
            Object rawState = states.get(i);
            if (!(rawState instanceof JSONObject)) return null;
            JSONObject state = (JSONObject) rawState;
            Object rawName = state.get("name");
            Object rawCount = state.get("num_values");
            Object rawType = state.get("type");
            if (rawName == null || rawCount == null || rawType == null) return null;

            int count;
            try {
                count = Integer.parseInt(rawCount.toString());
            } catch (NumberFormatException invalidCount) {
                return null;
            }
            if (count < 1) return null;
            int valueIndex = remaining % count;
            remaining /= count;

            names[i] = rawName.toString();
            Object rawPropertyValues = state.get("values");
            if (rawPropertyValues instanceof JSONArray) {
                JSONArray propertyValues = (JSONArray) rawPropertyValues;
                if (propertyValues.size() != count || valueIndex >= propertyValues.size()) return null;
                Object value = propertyValues.get(valueIndex);
                if (value == null) return null;
                values[i] = value.toString();
            } else if ("bool".equals(rawType.toString()) && count == 2) {
                // minecraft-data's boolean state ordering is true, then false.
                values[i] = valueIndex == 0 ? "true" : "false";
            } else {
                return null;
            }

            if (!isSafePropertyToken(names[i]) || !isSafePropertyToken(values[i])) return null;
        }
        if (remaining != 0) return null;

        StringBuilder result = new StringBuilder("minecraft:").append(getId()).append('[');
        for (int i = 0; i < names.length; i++) {
            if (i > 0) result.append(',');
            result.append(names[i]).append('=').append(values[i]);
        }
        return result.append(']').toString();
    }

    private int integer(String key) {
        return Integer.parseInt(json.get(key).toString());
    }

    private static boolean isSafePropertyToken(String value) {
        if (value == null || value.isEmpty()) return false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '[' || c == ']' || c == ',' || c == '=' || Character.isWhitespace(c)) return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "JsonMaterial{id=" + getId() + "}";
    }
}
