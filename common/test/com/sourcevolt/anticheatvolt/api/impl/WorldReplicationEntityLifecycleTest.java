package com.sourcevolt.anticheatvolt.api.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.impl.server.WorldReplicationHistory;

class WorldReplicationEntityLifecycleTest {

    @Test
    void entityIdReuseKeepsHistoricalUuidAndRemovalBoundaryDistinct() {
        WorldReplicationHistory history = new WorldReplicationHistory(64, 10_000L);
        UUID firstUuid = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID secondUuid = UUID.fromString("00000000-0000-0000-0000-000000000002");

        assertTrue(history.recordEntity(42, firstUuid, "world", "ZOMBIE",
                1, 64, 1, 0, 0, 0.7, 64, 0.7, 1.3, 65.8, 1.3,
                false, 10L));
        assertTrue(history.recordEntity(42, firstUuid, "world", "ZOMBIE",
                1, 64, 1, 0, 0, 0.7, 64, 0.7, 1.3, 65.8, 1.3,
                true, 20L));
        assertTrue(history.recordEntity(42, secondUuid, "world", "SKELETON",
                8, 64, 8, 90, 0, 7.7, 64, 7.7, 8.3, 65.8, 8.3,
                false, 30L));

        WorldReplicationHistory.EntityChange beforeRemoval =
                history.entityAtOrBefore("world", 42, 15L);
        WorldReplicationHistory.EntityChange removal =
                history.entityAtOrBefore("world", 42, 25L);
        WorldReplicationHistory.EntityChange reused =
                history.entityAtOrBefore("world", 42, 35L);

        assertNotNull(beforeRemoval);
        assertEquals(firstUuid, beforeRemoval.uuid);
        assertTrue(!beforeRemoval.removed);
        assertNotNull(removal);
        assertEquals(firstUuid, removal.uuid);
        assertTrue(removal.removed);
        assertNotNull(reused);
        assertEquals(secondUuid, reused.uuid);
        assertEquals("SKELETON", reused.type);
        assertEquals(8.0D, reused.x, 0.0D);
    }
}
