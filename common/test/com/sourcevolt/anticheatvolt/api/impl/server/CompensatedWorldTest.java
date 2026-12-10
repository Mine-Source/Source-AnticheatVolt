package com.sourcevolt.anticheatvolt.api.impl.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.block.Block;
import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.impl.server.block.CompensatedBlock;
import com.sourcevolt.anticheatvolt.api.impl.server.item.CompensatedMaterial;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.location.Difficulty;
import com.sourcevolt.anticheatvolt.api.location.Location;
import com.sourcevolt.anticheatvolt.api.location.World;

class CompensatedWorldTest {

    @Test
    void overlayOverridesPreviouslyCachedBlocksAndExpiresOnClear() {
        MutableWorld backing = new MutableWorld();
        Player player = (Player) Proxy.newProxyInstance(Player.class.getClassLoader(),
                new Class<?>[] { Player.class },
                (proxy, method, args) -> method.getName().equals("getUniqueId")
                        ? UUID.fromString("00000000-0000-0000-0000-000000000001") : null);
        CompensatedWorld view = new CompensatedWorld(player, backing);

        assertEquals("stone", view.getBlockAt(4, 70, -2).getType().getId());

        view.addTimingBlock(60_000, new CompensatedMaterial("dirt"), 4, 70, -2);
        backing.material = new CompensatedMaterial("dirt");

        // The pre-existing World cache must not hide a newly registered overlay.
        assertEquals("stone", view.getBlockAt(4, 70, -2).getType().getId());
        assertEquals("dirt", view.getBlockAt(5, 70, -2).getType().getId());
        assertEquals(1, view.getTrackedBlockTransitionCount());

        view.clearBlockHistory();
        assertEquals("dirt", view.getBlockAt(4, 70, -2).getType().getId());
        assertEquals(0, view.getTrackedBlockTransitionCount());
    }

    @Test
    void repeatedChangesPreserveTheOriginalCompensatedMaterial() {
        MutableWorld backing = new MutableWorld();
        CompensatedWorld view = new CompensatedWorld(null, backing);

        view.addTimingBlock(60_000, new CompensatedMaterial("dirt"), 0, 64, 0);
        backing.material = new CompensatedMaterial("dirt");
        view.addTimingBlock(60_000, new CompensatedMaterial("gold_block"), 0, 64, 0);
        backing.material = new CompensatedMaterial("gold_block");

        assertEquals("stone", view.getBlockAt(0, 64, 0).getType().getId());
        assertTrue(view.getTrackedBlockTransitionCount() <= 4096);
    }

    @Test
    void trackedTransitionCountExcludesExpiredEntriesWithoutBlockReads() {
        MutableWorld backing = new MutableWorld();
        CompensatedWorld view = new CompensatedWorld(null, backing);
        view.addTimingBlock(60_000, new CompensatedMaterial("dirt"), 1, 64, 1);

        assertEquals(0, view.getTrackedBlockTransitionCount(Long.MAX_VALUE));
    }

    @Test
    void expiringOverlayInvalidatesPreviouslyCachedCompensatedBlock() {
        MutableWorld backing = new MutableWorld();
        CompensatedWorld view = new CompensatedWorld(null, backing);

        assertEquals("stone", view.getBlockAt(2, 65, 3).getType().getId());
        view.addTimingBlock(60_000, new CompensatedMaterial("dirt"), 2, 65, 3);
        backing.material = new CompensatedMaterial("dirt");
        assertEquals("stone", view.getBlockAt(2, 65, 3).getType().getId());

        // Advance the cleanup clock deterministically instead of sleeping.
        view.cleanupExpiredTransitions(Long.MAX_VALUE);

        assertEquals("dirt", view.getBlockAt(2, 65, 3).getType().getId());
        assertEquals(0, view.getTrackedBlockTransitionCount());
    }

    private static final class MutableWorld extends World {
        private volatile Material material = new CompensatedMaterial("stone");

        @Override
        public String getName() {
            return "test";
        }

        @Override
        public Block getBlockAt0(int x, int y, int z) {
            return new CompensatedBlock(new Location(this, x, y, z), material);
        }

        @Override
        public Difficulty getDifficulty() {
            return Difficulty.NORMAL;
        }

        @Override
        public int getMaxHeight() {
            return 320;
        }

        @Override
        public int getMinHeight() {
            return -64;
        }

        @Override
        public java.util.List<Entity> getEntities() {
            return Collections.emptyList();
        }

        @Override
        public Optional<Entity> getEntityById(int id) {
            return Optional.empty();
        }

        @Override
        public java.util.List<Entity> getNearEntity(Location loc, double distance) {
            return Collections.emptyList();
        }

        @Override
        public boolean isChunkLoaded(int chunkX, int chunkZ) {
            return true;
        }

        @Override
        public Object getDefault() {
            return this;
        }
    }
}
