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

    @Test
    void replaceRefreshesTheExpiryTimestamp() {
        TimedHashMap<String, String> map = new TimedHashMap<>(1_000);
        map.put("key", "old");
        assertEquals("old", map.replace("key", "new"));

        map.cleanExpiredEntries(System.currentTimeMillis() + 500);
        assertEquals("new", map.get("key"));
    }

    @Test
    void computeAndMergeRefreshExpiryAndNullResultsRemoveTracking() {
        TimedHashMap<String, String> map = new TimedHashMap<>(1_000);
        map.put("key", "old");
        assertEquals("computed", map.compute("key", (key, value) -> "computed"));

        map.cleanExpiredEntries(System.currentTimeMillis() + 500);
        assertEquals("computed", map.get("key"));

        assertEquals("merged", map.merge("key", "ignored", (oldValue, newValue) -> "merged"));
        map.cleanExpiredEntries(System.currentTimeMillis() + 1_000);
        assertNull(map.get("key"));

        map.put("remove", "value");
        assertNull(map.compute("remove", (key, value) -> null));
        map.cleanExpiredEntries(System.currentTimeMillis() + 2_000);
        assertFalse(map.containsKey("remove"));
    }
}
