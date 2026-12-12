package com.sourcevolt.anticheatvolt.api.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.impl.server.WorldReplicationHistory;

/**
 * Deterministic model-based test for the timestamped block journal.
 * The seed is fixed so a failure is reproducible from CI logs.
 */
class WorldReplicationModelTest {

    @Test
    void randomizedBlockMutationsMatchReferenceTimeline() {
        final long seed = 0x5A17C0DEL;
        Random random = new Random(seed);
        WorldReplicationHistory history = new WorldReplicationHistory(8192, 20_000_000_000L);
        Map<String, String> current = new HashMap<>();
        Map<Long, Map<String, String>> expectedAtTime = new HashMap<>();

        for (int tick = 1; tick <= 5000; tick++) {
            int x = random.nextInt(32) - 16;
            int y = random.nextInt(96) - 32;
            int z = random.nextInt(32) - 16;
            String key = x + ":" + y + ":" + z;
            String before = current.getOrDefault(key, "minecraft:air");
            String[] states = {
                    "minecraft:air",
                    "minecraft:stone",
                    "minecraft:water[level=" + random.nextInt(8) + "]",
                    "minecraft:oak_stairs[facing=" + (random.nextBoolean() ? "east" : "west")
                            + ",half=" + (random.nextBoolean() ? "top" : "bottom") + "]",
                    "minecraft:oak_fence[east=" + random.nextBoolean()
                            + ",north=" + random.nextBoolean() + "]"
            };
            String after = states[random.nextInt(states.length)];
            long timestamp = tick * 10L;

            assertTrue(history.recordBlock("world", x, y, z, before, after,
                    before, after, timestamp), "seed=" + seed + " tick=" + tick);
            current.put(key, after);
            expectedAtTime.put(timestamp, new HashMap<>(current));

            // Check the exact state at the current event timestamp for the
            // coordinate just mutated, including property-bearing BlockData.
            assertEquals(after, history.blockDataAt("world", x, y, z, timestamp),
                    "seed=" + seed + " tick=" + tick);
            assertEquals(before, history.blockDataAt("world", x, y, z, timestamp - 1L),
                    "seed=" + seed + " tick=" + tick);
        }

        // Sample historical world states across the generated timeline.
        for (int sample = 0; sample < 250; sample++) {
            int tick = 1 + random.nextInt(5000);
            long timestamp = tick * 10L;
            Map<String, String> expected = expectedAtTime.get(timestamp);
            for (int probe = 0; probe < 8; probe++) {
                int x = random.nextInt(32) - 16;
                int y = random.nextInt(96) - 32;
                int z = random.nextInt(32) - 16;
                String key = x + ":" + y + ":" + z;
                String state = history.blockDataAt("world", x, y, z, timestamp);
                // A coordinate never changed by this time is unknown, not air.
                assertEquals(expected.get(key), state,
                        "seed=" + seed + " tick=" + tick + " coordinate=" + key);
            }
        }
    }
}
