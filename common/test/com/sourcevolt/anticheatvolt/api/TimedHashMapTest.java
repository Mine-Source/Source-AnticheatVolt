package com.sourcevolt.anticheatvolt.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class TimedHashMapTest {

    @Test
    void removesExpiredValuesInsteadOfOnlyTheirTimestamps() {
        TimedHashMap<String, String> map = new TimedHashMap<>(1_000);
        map.put("block", "stone");

        map.cleanExpiredEntries(System.currentTimeMillis() + 2_000);

        assertFalse(map.containsKey("block"));
        assertNull(map.get("block"));
    }

    @Test
    void refreshesExpiryWhenAValueIsReplaced() {
        TimedHashMap<String, String> map = new TimedHashMap<>(1_000);
        map.put("block", "stone");
        map.put("block", "dirt");

        map.cleanExpiredEntries(System.currentTimeMillis() + 500);
        assertEquals("dirt", map.get("block"));

        map.cleanExpiredEntries(System.currentTimeMillis() + 2_000);
        assertNull(map.get("block"));
    }

    @Test
    void computeIfAbsentValuesAlsoReceiveExpiryTracking() {
        TimedHashMap<String, String> map = new TimedHashMap<>(1_000);
        assertEquals("value", map.computeIfAbsent("key", ignored -> "value"));

        map.cleanExpiredEntries(System.currentTimeMillis() + 2_000);
        assertFalse(map.containsKey("key"));
    }
}
